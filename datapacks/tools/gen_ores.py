"""Writes datapacks/exile-ores from one table. Run from anywhere: python3 ores.py <repo>."""
import json, os, re, sys
root = sys.argv[1]
D = f"{root}/datapacks/exile-ores/data"
def w(path, obj):
    p = f"{D}/{path}"
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f: json.dump(obj, f, indent=2); f.write("\n")

# name, act, stone block, deepslate block (None = no variant), min, max, peak plateau(0), size, count, air_discard, condition_mod
ORES = [
 ("coal",     0, "minecraft:coal_ore",     "minecraft:deepslate_coal_ore",     0, 192, 17, 18, 0.0, None),
 ("copper",   0, "minecraft:copper_ore",   "minecraft:deepslate_copper_ore", -16, 112, 14, 12, 0.0, None),
 ("iron",     1, "minecraft:iron_ore",     "minecraft:deepslate_iron_ore",   -24,  72,  9, 10, 0.0, None),
 ("zinc",     1, "create:zinc_ore",        "create:deepslate_zinc_ore",      -16,  64,  9,  6, 0.0, "create"),
 ("redstone", 1, "minecraft:redstone_ore", "minecraft:deepslate_redstone_ore",-64, 16,  8,  5, 0.0, None),
 # Tin stone (cassiterite, SnO2), Exile Wilderness's block (#7): the Act 1 tin, mostly in stone above the deepslate;
 # where a vein runs down into the deepslate it is deepslate tin stone (the full ore set: Ian, 2026-12-13, #3485).
 ("tin",      1, "exile_wilderness:cassiterite_ore", "exile_wilderness:deepslate_cassiterite_ore", -16,  80,  9,  7, 0.0, "exile_wilderness"),
 ("gold",     2, "minecraft:gold_ore",     "minecraft:deepslate_gold_ore",   -64,  32,  9,  4, 0.3, None),
 # Silver (Ian, 2026-12-13, #3485: "add silver ore to the ore table"): Immersive Engineering's ore, its own placement
 # off, the Act 2 silver beside the cupel's (#1125). Deeper and scarcer than gold's upper reach, and below the surface
 # samples' reach (no loose sample).
 ("silver",   2, "immersiveengineering:ore_silver", "immersiveengineering:deepslate_ore_silver", -48, 40, 7, 3, 0.0, "immersiveengineering"),
 ("lapis",    3, "minecraft:lapis_ore",    "minecraft:deepslate_lapis_ore",  -64,  32,  7,  2, 0.0, None),
 ("diamond",  6, None,                     "minecraft:deepslate_diamond_ore",-64, -40,  8,  3, 0.5, None),
 # Echo-bearing deepslate, Exile Wilderness's block (#782): the Act 6 echo shards, deepest deepslate, rare.
 ("echo",     6, None,                     "exile_wilderness:echo_ore",      -64, -32,  5,  2, 0.5, "exile_wilderness"),
 # A gem, never money (README rule 8): single crystals, in mountains only (ORE_BIOMES), as vanilla places it.
 ("emerald",  2, "minecraft:emerald_ore",  "minecraft:deepslate_emerald_ore",-16, 256,  3, 24, 0.0, None),
 # Not an ore: water-bearing stone (Exile Legends, Living world idea 11). A band of wet stone that turns into a
 # seep when the block beside it is broken. Placed only when Exile Legends is loaded.
 ("wet_stone", 0, "exile_legends:wet_stone", None,                      8,  56, 24,  4, 0.0, "exile_legends"),
 # Late-tech ores (#937, late-tech hook 3): the mods' own placement is switched off below. Nickel is Oritech's (Act 7;
 # CelesTech's pentlandite is cut), titanium Cosmonautics' (ilmenite merged into it), spodumene CelesTech's (lithium).
 # Oritech's nickel numbers; titanium and spodumene kept deep for Act 8 (the mining tier gates them too).
 ("nickel",   7, "oritech:nickel_ore",     "oritech:deepslate_nickel_ore",   -64,  40, 16,  4, 0.0, "oritech"),
 ("titanium", 8, "rocketnautics:titanium_ore", "rocketnautics:deepslate_titanium_ore", -64, -8, 9, 5, 0.3, "rocketnautics"),
 ("spodumene",8, "celestech:spodumene_ore", "celestech:deepslate_spodumene_ore", -64, -8, 8, 5, 0.3, "celestech"),
]

# Our own ores Seamless Ores has no host variants for (#3129): the block placed in each other ore-bearing rock, so tin
# stone in granite looks like granite with cassiterite in it. Exile Wilderness registers them (WildOres.HOSTED); their
# loot is the base ore's.
HOSTED = {"exile_wilderness:cassiterite_ore": {
    "minecraft:granite": "exile_wilderness:granite_cassiterite_ore",
    "minecraft:diorite": "exile_wilderness:diorite_cassiterite_ore",
    "minecraft:andesite": "exile_wilderness:andesite_cassiterite_ore"}}


def hosted_targets(stone):
    """The host-rock targets for an ore placed in stone, before the stone target (the first that matches wins)."""
    return [{"target": {"predicate_type": "minecraft:block_match", "block": rock}, "state": {"Name": b}}
            for rock, b in HOSTED.get(stone, {}).items()]


# Ores kept to some biomes; every other ore goes in the whole Overworld.
ORE_BIOMES = {"emerald": "#c:is_mountain"}
# Space-tech ores that also vein underground in the Moon's crust (#943): they share one configured feature each
# (one ore block per feature) by matching a combined Overworld + lunar-rock replaceable tag.
MOON_ORES = {
    "titanium": (9, -64, 128, 12, "rocketnautics"),
    "spodumene": (9, -64, 96, 8, "celestech"),
    "nickel": (9, -64, 96, 8, "oritech"),
}
MOON_BIOMES = [
    "rocketnautics:lunar_highlands",
    "rocketnautics:lunar_maria",
    "rocketnautics:lunar_megaregolith",
    "rocketnautics:lunar_aged_chasm",
    "rocketnautics:lunar_aged_spikes",
    "rocketnautics:lunar_basalt_chasm",
    "rocketnautics:lunar_basalt_spikes",
]

feats = []
for name, act, stone, deep, lo, hi, size, count, air, cond in ORES:
    targets = hosted_targets(stone) if stone else []
    stone_tag = "exile_ores:lunar_stone_ore_replaceables" if name in MOON_ORES else "minecraft:stone_ore_replaceables"
    deep_tag = "exile_ores:lunar_deepslate_ore_replaceables" if name in MOON_ORES else "minecraft:deepslate_ore_replaceables"
    if stone:
        targets.append({"target": {"predicate_type": "minecraft:tag_match", "tag": stone_tag}, "state": {"Name": stone}})
    if deep:
        targets.append({"target": {"predicate_type": "minecraft:tag_match", "tag": deep_tag}, "state": {"Name": deep}})
    cf = {"type": "minecraft:ore", "config": {"size": size, "discard_chance_on_air_exposure": air, "targets": targets}}
    pf = {"feature": f"exile_ores:{name}", "placement": [
        {"type": "minecraft:count", "count": count},
        {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:trapezoid",
            "min_inclusive": {"absolute": lo}, "max_inclusive": {"absolute": hi}}},
        {"type": "minecraft:biome"}]}
    if cond:
        c = [{"type": "neoforge:mod_loaded", "modid": cond}]
        cf = {"neoforge:conditions": c, **cf}
        pf = {"neoforge:conditions": c, **pf}
    w(f"exile_ores/worldgen/configured_feature/{name}.json", cf)
    w(f"exile_ores/worldgen/placed_feature/{name}.json", pf)
    feats.append((name, cond))

# Act 9 Moon underground ores (#943): all 7 Rocketnautics lunar biomes receive rich titanium, lithium (spodumene),
# and nickel veins reusing the configured features above through the combined lunar-rock replaceable tags.
w("exile_ores/tags/worldgen/biome/is_moon.json", {
    "replace": False,
    "values": [{"id": b, "required": False} for b in MOON_BIOMES],
})
w("exile_ores/tags/block/lunar_stone_ore_replaceables.json", {
    "replace": False,
    "values": [
        "#minecraft:stone_ore_replaceables",
        {"id": "rocketnautics:lunar_rock", "required": False},
        {"id": "rocketnautics:lunar_fragmented_rock", "required": False},
        {"id": "rocketnautics:lunar_regolith", "required": False},
    ],
})
w("exile_ores/tags/block/lunar_deepslate_ore_replaceables.json", {
    "replace": False,
    "values": [
        "#minecraft:deepslate_ore_replaceables",
        {"id": "rocketnautics:lunar_aged_basalt", "required": False},
    ],
})
moon_ore_rows = []
ore_by_name = {n: (s_, d, sz) for n, _a, s_, d, _lo, _hi, sz, _ct, _air, _c in ORES}
for name, (m_act, m_lo, m_hi, m_count, m_mod) in MOON_ORES.items():
    s_, d, sz = ore_by_name[name]
    mods = list(dict.fromkeys(["rocketnautics", m_mod]))
    mc = [{"type": "neoforge:mod_loaded", "modid": m} for m in mods]
    w(f"exile_ores/worldgen/placed_feature/lunar_{name}.json", {
        "neoforge:conditions": mc,
        "feature": f"exile_ores:{name}",
        "placement": [
            {"type": "minecraft:count", "count": m_count},
            {"type": "minecraft:in_square"},
            {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform",
                "min_inclusive": {"absolute": m_lo}, "max_inclusive": {"absolute": m_hi}}},
            {"type": "minecraft:biome"},
        ],
    })
    w(f"exile_ores/neoforge/biome_modifier/add_lunar_{name}.json", {
        "neoforge:conditions": mc,
        "type": "neoforge:add_features",
        "biomes": "#exile_ores:is_moon",
        "features": f"exile_ores:lunar_{name}",
        "step": "underground_ores",
    })
    moon_ore_rows.append({
        "name": f"lunar_{name}",
        "act": m_act,
        "blocks": [b for b in (s_, d) if b],
        "dimension": "rocketnautics:moon",
        "min_y": m_lo,
        "max_y": m_hi,
        "size": sz,
        "count": m_count,
        "requires_mods": mods,
    })

# Stone blobs: rock types other mods add but whose own generation is off (Quark's world gen is disabled, Create places
# no limestone). name, act, block, min, max, size, count, biomes, condition_mod. One biome modifier each, so a stone
# can keep to its climate.
STONES = [
 ("limestone", 1, "create:limestone", 0, 96, 56, 2, "#minecraft:is_overworld", "create"),  # Act 1 quicklime source
 ("jasper",    0, "quark:jasper",     32, 128, 48, 2, "#minecraft:is_badlands", "quark"),
 ("shale",     0, "quark:shale",      0, 96, 48, 2, "#minecraft:is_taiga", "quark"),
 ("permafrost",0, "quark:permafrost", 48, 160, 48, 3, "#c:is_snowy", "quark"),
 # Wet stone in regional bands (#2940): the ORES row lays it everywhere; wet ground (rivers, swamps, #c:is_wet/overworld,
 # all in exile_core:floods) gets as much again on top, so a seep is likelier where the land is wet.
 ("wet_stone_wet", 0, "exile_legends:wet_stone", 8, 56, 24, 4, "#exile_core:floods", "exile_legends"),
]
# Quark's corundum (#949): its own generation is off. Small crystal pockets in the stone layer, one colour per climate,
# so a rockhound travels for the set. The blocks grow their clusters as Quark's do; waxing stops that.
CORUNDUM = [("red", "#minecraft:is_badlands"), ("orange", "#minecraft:is_savanna"), ("yellow", "#c:is_desert"),
            ("green", "#minecraft:is_jungle"), ("blue", "#minecraft:is_ocean"), ("indigo", "#minecraft:is_forest"),
            ("violet", "#minecraft:is_mountain"), ("white", "#c:is_snowy"), ("black", "#c:is_swamp")]
STONES += [(f"{c}_corundum", 2, f"quark:{c}_corundum", 0, 48, 10, 1, biomes, "quark") for c, biomes in CORUNDUM]
for name, act, block, lo, hi, size, count, biomes, cond in STONES:
    c = [{"type": "neoforge:mod_loaded", "modid": cond}]
    w(f"exile_ores/worldgen/configured_feature/{name}.json", {"neoforge:conditions": c, "type": "minecraft:ore", "config": {
        "size": size, "discard_chance_on_air_exposure": 0.0, "targets": [
            {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:stone_ore_replaceables"}, "state": {"Name": block}}]}})
    w(f"exile_ores/worldgen/placed_feature/{name}.json", {"neoforge:conditions": c, "feature": f"exile_ores:{name}", "placement": [
        {"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform",
            "min_inclusive": {"absolute": lo}, "max_inclusive": {"absolute": hi}}},
        {"type": "minecraft:biome"}]})
    w(f"exile_ores/neoforge/biome_modifier/add_{name}.json", {"neoforge:conditions": c,
        "type": "neoforge:add_features", "biomes": biomes, "features": f"exile_ores:{name}", "step": "underground_ores"})

# The Nether (#41): Acts 4 and 5. Vanilla's Nether ore features (Incendium's biomes list them too) are removed from
# every Nether biome and these placed instead. Cobalt is Neo Tinkers' ore with its own generation switched off
# (exile-progression's tconstruct cobalt_ore modifier). name, act, block, target ("block:" or "tag:"), min, max, size,
# count, air_discard, condition_mod. Vanilla's numbers, one feature per ore for every Nether biome.
NETHER = [
 ("nether_quartz",  4, "minecraft:nether_quartz_ore", "block:minecraft:netherrack",      10, 117, 14, 16, 0.0, None),
 ("nether_gold",    4, "minecraft:nether_gold_ore",   "block:minecraft:netherrack",      10, 117, 10, 10, 0.0, None),
 ("cobalt",         5, "tconstruct:cobalt_ore",       "block:minecraft:netherrack",       8, 118,  5,  6, 0.0, "tconstruct"),
 ("ancient_debris", 5, "minecraft:ancient_debris",    "tag:minecraft:base_stone_nether",  8,  24,  3,  2, 1.0, None),
]
VANILLA_NETHER = ["ore_gold_nether", "ore_quartz_nether", "ore_gold_deltas", "ore_quartz_deltas",
                  "ore_ancient_debris_large", "ore_debris_small"]
nether = []
for name, act, block, target, lo, hi, size, count, air, cond in NETHER:
    kind, ref = target.split(":", 1)
    pred = {"predicate_type": "minecraft:tag_match", "tag": ref} if kind == "tag" else {"predicate_type": "minecraft:block_match", "block": ref}
    cf = {"type": "minecraft:ore", "config": {"size": size, "discard_chance_on_air_exposure": air,
          "targets": [{"target": pred, "state": {"Name": block}}]}}
    pf = {"feature": f"exile_ores:{name}", "placement": [
        {"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform",
            "min_inclusive": {"absolute": lo}, "max_inclusive": {"absolute": hi}}},
        {"type": "minecraft:biome"}]}
    if cond:
        c = [{"type": "neoforge:mod_loaded", "modid": cond}]
        cf = {"neoforge:conditions": c, **cf}
        pf = {"neoforge:conditions": c, **pf}
        w(f"exile_ores/neoforge/biome_modifier/add_{name}.json", {"neoforge:conditions": c,
          "type": "neoforge:add_features", "biomes": "#minecraft:is_nether", "features": f"exile_ores:{name}",
          "step": "underground_decoration"})
    w(f"exile_ores/worldgen/configured_feature/{name}.json", cf)
    w(f"exile_ores/worldgen/placed_feature/{name}.json", pf)
    nether.append((name, cond))
# No steps given: removed from whichever step a biome lists them in (vanilla and Incendium use underground_decoration).
w("exile_ores/neoforge/biome_modifier/remove_vanilla_nether_ores.json", {
  "type": "neoforge:remove_features", "biomes": "#minecraft:is_nether",
  "features": [f"minecraft:{v}" for v in VANILLA_NETHER]})
w("exile_ores/neoforge/biome_modifier/add_nether_ores.json", {
  "type": "neoforge:add_features", "biomes": "#minecraft:is_nether",
  "features": [f"exile_ores:{n}" for n, c in nether if not c], "step": "underground_decoration"})

# Act 8 ores that are not plain blobs: Oritech's uranium patches (uraninite with its crystals, deep in the Overworld) and
# its platinum in the outer End (end stone only; the main island stays bare). Oritech's own numbers, its own features
# switched off below. Enderite (#1073), Exile Wilderness's block, is the outer End's gear metal: smaller and rarer
# veins than platinum, half of those touching air discarded so it is dug for, not picked off island faces.
# name, act, configured feature, placement, biomes, step, blocks, dimension, min y, max y, condition mod.
SPECIAL = [
 ("uranium", 8, {"type": "oritech:uranium_patch", "config": {"blockId": "oritech:deepslate_uranium_ore",
                 "crystalId": "oritech:uranium_crystal", "number": 5}},
  [{"type": "minecraft:count", "count": 2}, {"type": "minecraft:in_square"},
   {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform",
    "min_inclusive": {"above_bottom": 0}, "max_inclusive": {"above_bottom": 40}}},
   {"type": "minecraft:environment_scan", "direction_of_search": "up", "max_steps": 9,
    "target_condition": {"type": "minecraft:has_sturdy_face", "direction": "down"},
    "allowed_search_condition": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}},
   {"type": "minecraft:random_offset", "xz_spread": 0, "y_spread": -1}, {"type": "minecraft:biome"}],
  "#minecraft:is_overworld", "underground_ores", ["oritech:deepslate_uranium_ore", "oritech:uranium_crystal"],
  "overworld", -64, -24, "oritech"),
 ("platinum", 8, {"type": "minecraft:ore", "config": {"size": 5, "discard_chance_on_air_exposure": 0.3, "targets": [
                 {"target": {"predicate_type": "minecraft:block_match", "block": "minecraft:end_stone"},
                  "state": {"Name": "oritech:endstone_platinum_ore"}}]}},
  [{"type": "minecraft:count", "count": 40}, {"type": "minecraft:in_square"},
   {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform",
    "min_inclusive": {"above_bottom": 10}, "max_inclusive": {"below_top": 10}}}, {"type": "minecraft:biome"}],
  {"type": "neoforge:and", "values": ["#minecraft:is_end", {"type": "neoforge:not", "value": "minecraft:the_end"}]},
  "underground_ores", ["oritech:endstone_platinum_ore"], "the_end", 0, 256, "oritech"),
 ("enderite", 8, {"type": "minecraft:ore", "config": {"size": 4, "discard_chance_on_air_exposure": 0.5, "targets": [
                 {"target": {"predicate_type": "minecraft:block_match", "block": "minecraft:end_stone"},
                  "state": {"Name": "exile_wilderness:enderite_ore"}}]}},
  [{"type": "minecraft:count", "count": 16}, {"type": "minecraft:in_square"},
   {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform",
    "min_inclusive": {"above_bottom": 10}, "max_inclusive": {"below_top": 10}}}, {"type": "minecraft:biome"}],
  {"type": "neoforge:and", "values": ["#minecraft:is_end", {"type": "neoforge:not", "value": "minecraft:the_end"}]},
  "underground_ores", ["exile_wilderness:enderite_ore"], "the_end", 0, 256, "exile_wilderness"),
 # Monazite (Ian, 2026-12-13, #2782: thorium "from monazite ore, scattered seldom"): Electrodynamics' thorium ore, its
 # own placement off in its config, shown as Monazite (Exile Core's one_name pack). Small pockets, one chunk in six:
 # rarer than any other Overworld ore, so thorium's common road stays the uranium leach's byproduct.
 ("monazite", 8, {"type": "minecraft:ore", "config": {"size": 4, "discard_chance_on_air_exposure": 0.0, "targets": [
                 {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:stone_ore_replaceables"},
                  "state": {"Name": "electrodynamics:orethorium"}},
                 {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:deepslate_ore_replaceables"},
                  "state": {"Name": "electrodynamics:deepslateorethorium"}}]}},
  [{"type": "minecraft:rarity_filter", "chance": 6}, {"type": "minecraft:in_square"},
   {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform",
    "min_inclusive": {"absolute": -40}, "max_inclusive": {"absolute": 24}}}, {"type": "minecraft:biome"}],
  "#minecraft:is_overworld", "underground_ores", ["electrodynamics:orethorium", "electrodynamics:deepslateorethorium"],
  "overworld", -40, 24, "electrodynamics"),
]
for name, act, cf, placement, biomes, step, blocks, dim, lo, hi, mod in SPECIAL:
    c = [{"type": "neoforge:mod_loaded", "modid": mod}]
    w(f"exile_ores/worldgen/configured_feature/{name}.json", {"neoforge:conditions": c, **cf})
    w(f"exile_ores/worldgen/placed_feature/{name}.json", {"neoforge:conditions": c, "feature": f"exile_ores:{name}",
                                                          "placement": placement})
    w(f"exile_ores/neoforge/biome_modifier/add_{name}.json", {"neoforge:conditions": c, "type": "neoforge:add_features",
      "biomes": biomes, "features": f"exile_ores:{name}", "step": step})

# The mods' own placement of the ores above, switched off (same path wins), as Create's zinc is below. Oritech's
# Overworld platinum and CelesTech's ilmenite are already off in exile-progression (late-tech gen.py); menas_tier1
# also placed CelesTech's pentlandite, which is cut (Oritech's nickel is the one nickel ore).
MOD_ORES_OFF = ["oritech:ore_nickel", "oritech:ore_platinum_end", "oritech:uranium_patch",
                "rocketnautics:add_titanium_ore", "celestech:menas_tier1"]
for f in MOD_ORES_OFF:
    ns, path = f.split(":")
    w(f"{ns}/neoforge/biome_modifier/{path}.json", {"type": "neoforge:none"})

# Vanilla's Overworld ore features, all removed (the ORES table above places the pack's own).
VANILLA = ["ore_coal_upper","ore_coal_lower","ore_iron_upper","ore_iron_middle","ore_iron_small",
 "ore_gold","ore_gold_lower","ore_gold_extra","ore_redstone","ore_redstone_lower",
 "ore_diamond","ore_diamond_medium","ore_diamond_large","ore_diamond_buried",
 "ore_lapis","ore_lapis_buried","ore_copper","ore_copper_large","ore_emerald",
 # Upper blobs of the rocks that are now whole regions (Exile Wilderness country rock, #1775).
 "ore_granite_upper","ore_diorite_upper","ore_andesite_upper"]
w("exile_ores/neoforge/biome_modifier/remove_vanilla_ores.json", {
  "type": "neoforge:remove_features", "biomes": "#minecraft:is_overworld",
  "features": [f"minecraft:{v}" for v in VANILLA], "steps": "underground_ores"})
w("exile_ores/neoforge/biome_modifier/add_ores.json", {
  "type": "neoforge:add_features", "biomes": "#minecraft:is_overworld",
  "features": [f"exile_ores:{n}" for n, c in feats if not c and n not in ORE_BIOMES], "step": "underground_ores"})
for n, c in feats:
    if n in ORE_BIOMES:
        w(f"exile_ores/neoforge/biome_modifier/add_{n}.json", {
          "type": "neoforge:add_features", "biomes": ORE_BIOMES[n],
          "features": f"exile_ores:{n}", "step": "underground_ores"})
    elif c:
        w(f"exile_ores/neoforge/biome_modifier/add_{n}.json", {
          "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": c}],
          "type": "neoforge:add_features", "biomes": "#minecraft:is_overworld",
          "features": f"exile_ores:{n}", "step": "underground_ores"})
# Create places its own zinc and striated stone; switch its ore modifiers off (same path wins).
for f in ["zinc_ore", "striated_ores_overworld"]:
    w(f"create/neoforge/biome_modifier/{f}.json", {"type": "neoforge:none"})
# Rich deposits (#1271; Resource Nodes was cut, Ian 2026-11-30: "Universally, I don't like the ore system in the vision
# of the mod I have"). A Satiscraftory miner reads the real ore under it, so ordinary ground is a trickle and a deposit
# is a mine. A deposit forms only far out: in the Frontier ring or beyond, or the ore's own act ring if that is farther
# (exile_wilderness:ring), in one chunk in DEPOSIT_RARITY for each ore. exile_wilderness:deposit puts several veins of
# the ore at its own depths and a tell on the ground above: a boulder of the host rock with the ore showing through, so
# rich ground can be read from the surface. The Nether has none (its heightmap is the roof).
RING_OF_ACT = {0: "wake", 1: "settling", 2: "settling", 3: "frontier", 4: "frontier", 5: "hardlands", 6: "hardlands",
               7: "outlands", 8: "outlands", 9: "outlands"}
RING_ORDER = ["wake", "settling", "frontier", "hardlands", "outlands"]
DEPOSIT_FROM = "frontier"   # never nearer spawn than this
DEPOSIT_RARITY = 64         # one try per 64 chunks for each ore (Ian, 2026-11-30: "Deposits commoner"; was 128)
DEPOSIT_VEINS = {"type": "minecraft:uniform", "min_inclusive": 4, "max_inclusive": 6}
DEPOSIT_SIZE, DEPOSIT_SPREAD = 24, 6
DEPOSIT_ORES = ["coal", "copper", "iron", "zinc", "redstone", "tin", "gold", "silver", "lapis", "diamond", "nickel"]
# Lead is TFMG's own placement (not in ORES), Act 2; its depths are TFMG's band.
DEPOSIT_EXTRA = [("lead", 2, "tfmg:lead_ore", "tfmg:deepslate_lead_ore", -16, 64, "tfmg")]
# The rocks each deposit forms in (#1775): the region's country rock hints at what lies under it. Weights and rocks are
# Exile Wilderness's (rings/overworld.json). A deposit held to a share of the rocks is tried that much oftener, so there
# are as many of each as before.
DEPOSIT_ROCKS = {
 "coal": ["minecraft:stone", "minecraft:sandstone", "quark:shale"],
 "copper": ["minecraft:andesite", "minecraft:diorite", "minecraft:sandstone"],
 "iron": ["minecraft:stone", "minecraft:smooth_basalt", "bloomingnature:cragstone"],
 "zinc": ["create:limestone", "quark:shale"],
 "redstone": ["minecraft:tuff", "minecraft:andesite"],
 "tin": ["minecraft:granite"],
 "gold": ["minecraft:granite", "minecraft:diorite", "bloomingnature:cragstone"],
 "silver": ["minecraft:andesite", "create:limestone"],
 "lapis": ["create:limestone", "bloomingnature:cragstone"],
 "diamond": ["minecraft:tuff", "minecraft:smooth_basalt"],
 "nickel": ["minecraft:smooth_basalt", "minecraft:diorite"],
 "lead": ["create:limestone", "minecraft:sandstone"],
}
ROCK_WEIGHTS = json.load(open(f"{root}/mods/exile-wilderness/src/main/resources/data/exile_wilderness/rings/overworld.json"))["country_rock"]["rocks"]


def deposit_chance(name):
    """One try in this many chunks inside the deposit's own rocks."""
    share = sum(ROCK_WEIGHTS[r] for r in DEPOSIT_ROCKS[name]) / sum(ROCK_WEIGHTS.values())
    return max(1, round(DEPOSIT_RARITY * share))


STONE_TELL = [("minecraft:cobblestone", 5), ("minecraft:stone", 3)]
DEEP_TELL = [("minecraft:cobbled_deepslate", 5), ("minecraft:deepslate", 3)]


def deposit_ring(act):
    own = RING_OF_ACT[act]
    return max(own, DEPOSIT_FROM, key=RING_ORDER.index)


deposit_rows = {n: (a, s_, d, lo, hi, c) for n, a, s_, d, lo, hi, sz, ct, air, c in ORES}
deposit_rows.update({n: (a, s_, d, lo, hi, c) for n, a, s_, d, lo, hi, c in DEPOSIT_EXTRA})
deposits = []
for name in DEPOSIT_ORES + [n for n, *_ in DEPOSIT_EXTRA]:
    act, stone, deep, lo, hi, cond = deposit_rows[name]
    ring = deposit_ring(act)
    targets = hosted_targets(stone) if stone else []
    if stone:
        targets.append({"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:stone_ore_replaceables"}, "state": {"Name": stone}})
    if deep:
        targets.append({"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:deepslate_ore_replaceables"}, "state": {"Name": deep}})
    tell = (STONE_TELL if stone else DEEP_TELL) + [(stone or deep, 2 if stone else 1)]
    c = [{"type": "neoforge:mod_loaded", "modid": m} for m in dict.fromkeys(["exile_wilderness"] + ([cond] if cond else []))]
    w(f"exile_ores/worldgen/configured_feature/deposit_{name}.json", {"neoforge:conditions": c,
      "type": "exile_wilderness:deposit", "config": {
          "targets": targets, "veins": DEPOSIT_VEINS, "size": DEPOSIT_SIZE, "spread": DEPOSIT_SPREAD,
          "min_y": lo, "max_y": hi, "tell_radius": 1,
          "tell": {"type": "minecraft:weighted_state_provider",
                   "entries": [{"weight": wt, "data": {"Name": b}} for b, wt in tell]}}})
    w(f"exile_ores/worldgen/placed_feature/deposit_{name}.json", {"neoforge:conditions": c,
      "feature": f"exile_ores:deposit_{name}", "placement": [
          # The seed-time ore plan (#1674): the same odds as a rarity filter and an in-square spread, rolled from the
          # world seed, the ore and the chunk, so the realm history can read the ore bodies before any chunk generates.
          {"type": "exile_wilderness:ore_plan", "ore": name, "chance": deposit_chance(name)},
          {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG"},
          {"type": "exile_wilderness:ring", "from": ring},
          {"type": "exile_wilderness:country_rock", "rocks": DEPOSIT_ROCKS[name]},
          {"type": "minecraft:biome"}]})
    w(f"exile_ores/neoforge/biome_modifier/add_deposit_{name}.json", {"neoforge:conditions": c,
      "type": "neoforge:add_features", "biomes": "#minecraft:is_overworld",
      "features": f"exile_ores:deposit_{name}", "step": "underground_ores"})
    deposits.append({"name": name, "act": act, "ring": ring, "blocks": [b for b in (stone, deep) if b],
                     "min_y": lo, "max_y": hi, "rarity": deposit_chance(name), "rocks": DEPOSIT_ROCKS[name], "requires_mod": cond})
# Surface ore samples (#792, #793), the Act 0 rung of the ore-cue ladder (docs/progression/signatures.md): a few
# pebbles of an ore on the ground over a shallow vein. Exile Core owns the blocks (rockhound/OreSamples, loose_<ore>);
# Exile Wilderness's ore_sample feature looks SAMPLE_REACH blocks down from the surface for #c:ores/<kind> and lays the
# sample above what it finds, so a sample lies only over a vein and nothing keeps a map. Only shallow ores get one: a
# band whose top comes at least SAMPLE_BAND blocks inside the reach below a sea-level shore. Deep, Nether and End ores
# are the scanner's and the core sample's; wet stone is not an ore.
SEA_LEVEL, SAMPLE_REACH, SAMPLE_BAND, SAMPLES_PER_CHUNK = 63, 24, 8, 3
NOT_ORES = {"wet_stone"}
SAMPLE_ORES = [n for n, a, s_, d, lo, hi, *_ in ORES
               if n not in NOT_ORES and hi >= SEA_LEVEL - SAMPLE_REACH + SAMPLE_BAND]
CORE = f"{root}/mods/exile-core/src/main/resources"
with open(f"{root}/mods/exile-core/src/main/java/com/cybersicilian/exile_core/rockhound/OreSamples.java") as f:
    java_ores = re.findall(r'"(\w+)"', re.search(r"ORES = List\.of\(([^)]*)\)", f.read()).group(1))
assert java_ores == SAMPLE_ORES, f"OreSamples.ORES {java_ores} != gen_ores SAMPLE_ORES {SAMPLE_ORES}"


def wc(path, obj):
    p = f"{CORE}/{path}"
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f: json.dump(obj, f, indent=2); f.write("\n")


def ore_texture(block):
    ns, path = block.split(":")
    return f"{ns}:block/{path}"


sample_rows = {n: (s_ or d) for n, a, s_, d, *_ in ORES}
for n in SAMPLE_ORES:
    block = f"loose_{n}"
    wc(f"assets/exile_core/blockstates/{block}.json", {"variants": {"": [
        {"model": f"exile_core:block/{block}", **({"y": r} if r else {})} for r in (0, 90, 180, 270)]}})
    wc(f"assets/exile_core/models/block/{block}.json", {"parent": "exile_core:block/ore_sample_template",
                                                        "textures": {"rock": ore_texture(sample_rows[n])}})
    wc(f"assets/exile_core/models/item/{block}.json", {"parent": f"exile_core:block/{block}"})
    wc(f"data/exile_core/loot_table/blocks/{block}.json", {"type": "minecraft:block",
      "random_sequence": f"exile_core:blocks/{block}", "pools": [{"rolls": 1, "bonus_rolls": 0,
        "entries": [{"type": "minecraft:item", "name": f"exile_core:{block}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
sc = [{"type": "neoforge:mod_loaded", "modid": m} for m in ("exile_wilderness", "exile_core")]
w("exile_ores/worldgen/configured_feature/ore_samples.json", {"neoforge:conditions": sc,
  "type": "exile_wilderness:ore_sample", "config": {"reach": SAMPLE_REACH, "samples": [
      {"ores": f"#c:ores/{n}", "sample": {"Name": f"exile_core:loose_{n}"}} for n in SAMPLE_ORES]}})
w("exile_ores/worldgen/placed_feature/ore_samples.json", {"neoforge:conditions": sc,
  "feature": "exile_ores:ore_samples", "placement": [
      {"type": "minecraft:count", "count": SAMPLES_PER_CHUNK}, {"type": "minecraft:in_square"},
      {"type": "minecraft:heightmap", "heightmap": "MOTION_BLOCKING_NO_LEAVES"},
      {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}},
      {"type": "minecraft:biome"}]})
# After the ores and deposits (underground_ores), with the loose rocks.
w("exile_ores/neoforge/biome_modifier/add_ore_samples.json", {"neoforge:conditions": sc,
  "type": "neoforge:add_features", "biomes": "#minecraft:is_overworld",
  "features": "exile_ores:ore_samples", "step": "vegetal_decoration"})
# Ore geodes (Ian, 2026-12-09: "let's have ore geodes and make ores look nicer"). Vanilla's geode feature, the crust and
# the calcite under it as the amethyst geode's (so a crust in a cave wall reads as a geode), lined with the metal's own
# druse and grown with its own crystals (Exile Wilderness's blocks, WildOres.GEODES, drawn in designs_ores.py), at the
# metal's own depths. Crystals grow only beside the few lining blocks of the alternate layer, as amethyst's grow off its
# budding blocks, and nothing regrows: a geode is a find worth a handful of raw ore and a wall of building stone, not a
# deposit (those stay the miners', above). name, act, druse, crystals, min y, max y, condition mods.
GEODE_RARITY = 64   # one try per 64 chunks for each metal; five metals, about one geode in 13 chunks in all
GEODES = [
 ("iron",   1, "hematite_druse",    "hematite_rose",       -24, 56, []),
 ("copper", 0, "malachite_druse",   "native_copper",       -16, 80, []),
 ("gold",   2, "gold_quartz_druse", "wire_gold",           -56, 16, []),
 ("tin",    1, "cassiterite_druse", "cassiterite_cluster",  -8, 64, ["chemlib"]),
 ("zinc",   1, "smithsonite_druse", "sphalerite_cluster",  -16, 48, ["create"]),
]
with open(f"{root}/mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/block/WildOres.java") as f:
    java_geodes = re.findall(r'"(\w+)"', re.search(r"GEODES = java\.util\.List\.of\(([^)]*)\)", f.read()).group(1))
assert java_geodes == [b for g in GEODES for b in g[2:4]], f"WildOres.GEODES {java_geodes} != gen_ores GEODES"


def state(block, **props):
    return {"type": "minecraft:simple_state_provider", "state": {"Name": block, **({"Properties": props} if props else {})}}


geodes = []
for name, act, druse, crystal, lo, hi, mods in GEODES:
    c = [{"type": "neoforge:mod_loaded", "modid": m} for m in ["exile_wilderness"] + mods]
    lining = f"exile_wilderness:{druse}"
    w(f"exile_ores/worldgen/configured_feature/geode_{name}.json", {"neoforge:conditions": c, "type": "minecraft:geode",
      "config": {
          "blocks": {"filling_provider": state("minecraft:air"), "inner_layer_provider": state(lining),
                     "alternate_inner_layer_provider": state(lining),
                     "middle_layer_provider": state("minecraft:calcite"),
                     "outer_layer_provider": state("minecraft:smooth_basalt"),
                     "inner_placements": [{"Name": f"exile_wilderness:{crystal}",
                                           "Properties": {"facing": "up", "waterlogged": "false"}}],
                     "cannot_replace": "#minecraft:features_cannot_replace",
                     "invalid_blocks": "#minecraft:geode_invalid_blocks"},
          "layers": {"filling": 1.7, "inner_layer": 2.2, "middle_layer": 3.2, "outer_layer": 4.2},
          "crack": {"generate_crack_chance": 0.95, "base_crack_size": 2.0, "crack_point_offset": 2},
          "use_potential_placements_chance": 0.35, "use_alternate_layer0_chance": 0.083,
          "placements_require_layer0_alternate": True,
          "outer_wall_distance": {"type": "minecraft:uniform", "min_inclusive": 4, "max_inclusive": 6},
          "distribution_points": {"type": "minecraft:uniform", "min_inclusive": 3, "max_inclusive": 4},
          "point_offset": {"type": "minecraft:uniform", "min_inclusive": 1, "max_inclusive": 2},
          "min_gen_offset": -16, "max_gen_offset": 16, "noise_multiplier": 0.05, "invalid_blocks_threshold": 1}})
    w(f"exile_ores/worldgen/placed_feature/geode_{name}.json", {"neoforge:conditions": c,
      "feature": f"exile_ores:geode_{name}", "placement": [
          {"type": "minecraft:rarity_filter", "chance": GEODE_RARITY}, {"type": "minecraft:in_square"},
          {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform",
              "min_inclusive": {"absolute": lo}, "max_inclusive": {"absolute": hi}}},
          {"type": "minecraft:biome"}]})
    # Vanilla places its amethyst geode in local_modifications, after the carvers: the crust can open on a cave.
    w(f"exile_ores/neoforge/biome_modifier/add_geode_{name}.json", {"neoforge:conditions": c,
      "type": "neoforge:add_features", "biomes": "#minecraft:is_overworld",
      "features": f"exile_ores:geode_{name}", "step": "local_modifications"})
    geodes.append({"name": name, "act": act, "lining": lining, "crystals": f"exile_wilderness:{crystal}",
                   "min_y": lo, "max_y": hi, "rarity": GEODE_RARITY, "requires_mods": mods})
# Act 3 drive shards come from mining real ore far out (#1116, #1271). They came from Resource Node harvests until
# Resource Nodes was cut (Ian, 2026-11-30); now any Overworld ore block broken in the Frontier ring or beyond, by hand
# or by a Create drill, turns one up one time in SHARD_ODDS. exile_wilderness:ring reads the block's own position.
SHARD_ODDS = 50
shard_ores = sorted({b for n, a, s_, d, *_ in ORES for b in (s_, d) if b} | {b for _, _, s_, d, *_ in DEPOSIT_EXTRA for b in (s_, d) if b})
w("exile_ores/loot_table/drive_shard_from_ore.json", {"type": "minecraft:block", "pools": [{"rolls": 1,
  "entries": [{"type": "minecraft:item", "name": "exile_core:drive_shard"}],
  "conditions": [{"condition": "minecraft:random_chance", "chance": round(1 / SHARD_ODDS, 6)}]}]})
w("exile_ores/loot_modifiers/drive_shard_from_ore.json", {
  "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "exile_core"}, {"type": "neoforge:mod_loaded", "modid": "exile_wilderness"}],
  "type": "neoforge:add_table", "table": "exile_ores:drive_shard_from_ore",
  "conditions": [
    {"condition": "minecraft:any_of", "terms": [
        {"condition": "neoforge:loot_table_id", "loot_table_id": b.replace(":", ":blocks/", 1)} for b in shard_ores]},
    {"condition": "exile_wilderness:ring", "rings": RING_ORDER[RING_ORDER.index("frontier"):], "default": False}]})
w("neoforge/loot_modifiers/global_loot_modifiers.json", {"replace": False, "entries": ["exile_ores:drive_shard_from_ore"]})
# The table, for tests and the Ledger later.
w("exile_ores/ore_table.json", {"_comment": "Generated by datapacks/tools/gen_ores.py. One row per ore; act = the act whose tier mines it.",
  "ores": [{"name": n, "act": a, "blocks": [b for b in (s, d) if b] + [h for b in (s, d) if b for h in HOSTED.get(b, {}).values()], "min_y": lo, "max_y": hi, "size": sz, "count": ct, "requires_mod": c,
            **({"biomes": ORE_BIOMES[n]} if n in ORE_BIOMES else {}),
            **({"sample": f"exile_core:loose_{n}"} if n in SAMPLE_ORES else {})}
           for n, a, s, d, lo, hi, sz, ct, air, c in ORES]
          + [{"name": n, "act": a, "blocks": [b], "dimension": "the_nether", "min_y": lo, "max_y": hi, "size": sz,
              "count": ct, "requires_mod": c} for n, a, b, tg, lo, hi, sz, ct, air, c in NETHER]
          + [{"name": n, "act": a, "blocks": bl, "dimension": dim, "min_y": lo, "max_y": hi, "requires_mod": mod}
             for n, a, cf, pl, bi, st, bl, dim, lo, hi, mod in SPECIAL],
  "stones": [{"name": n, "act": a, "block": b, "min_y": lo, "max_y": hi, "size": sz, "count": ct, "biomes": bi, "requires_mod": c}
             for n, a, b, lo, hi, sz, ct, bi, c in STONES],
  "deposits": deposits,
  "geodes": geodes,
  "moon_ores": moon_ore_rows,
  "removed_vanilla_features": [f"minecraft:{v}" for v in VANILLA + VANILLA_NETHER]})
