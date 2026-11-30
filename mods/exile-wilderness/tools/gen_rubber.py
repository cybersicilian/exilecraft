#!/usr/bin/env python3
"""Writes the rubber tree (#7): the rubber log's states, models, loot and tags, the latex item, and the jungle tree
feature that places it (weeping, ready to tap). Run from anywhere: python3 gen_rubber.py"""
import json
import os

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
NS = "exile_wilderness"


def w(path, obj):
    p = os.path.join(RES, path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def merge_tag(path, value):
    p = os.path.join(RES, path)
    tag = json.load(open(p)) if os.path.exists(p) else {"values": []}
    if value not in tag["values"]:
        tag["values"].append(value)
    w(path, tag)


ROT = {"x": {"x": 90, "y": 90}, "y": {}, "z": {"x": 90}}
w(f"assets/{NS}/blockstates/rubber_log.json", {"variants": {
    f"axis={a},weeping={str(wet).lower()}": {"model": f"{NS}:block/rubber_log{'_weeping' if wet else ''}", **r}
    for a, r in ROT.items() for wet in (False, True)}})
for suffix in ("", "_weeping"):
    w(f"assets/{NS}/models/block/rubber_log{suffix}.json", {"parent": "minecraft:block/cube_column", "textures": {
        "side": f"{NS}:block/rubber_log{suffix}", "end": f"{NS}:block/rubber_log_top"}})
w(f"assets/{NS}/models/item/rubber_log.json", {"parent": f"{NS}:block/rubber_log"})
w(f"assets/{NS}/models/item/latex.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/latex"}})
w(f"data/{NS}/loot_table/blocks/rubber_log.json", {"type": "minecraft:block", "random_sequence": f"{NS}:blocks/rubber_log",
    "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}],
               "entries": [{"type": "minecraft:item", "name": f"{NS}:rubber_log"}]}]})
# A jungle log in every family way: planks, fuel, axes, congruency all come through #minecraft:jungle_logs.
merge_tag("data/minecraft/tags/block/jungle_logs.json", f"{NS}:rubber_log")
merge_tag("data/minecraft/tags/item/jungle_logs.json", f"{NS}:rubber_log")

w(f"data/{NS}/worldgen/configured_feature/rubber_tree.json", {"type": "minecraft:tree", "config": {
    "ignore_vines": True, "force_dirt": False,
    "dirt_provider": {"type": "minecraft:simple_state_provider", "state": {"Name": "minecraft:dirt"}},
    "trunk_provider": {"type": "minecraft:simple_state_provider", "state": {
        "Name": f"{NS}:rubber_log", "Properties": {"axis": "y", "weeping": "true"}}},
    "trunk_placer": {"type": "minecraft:straight_trunk_placer", "base_height": 7, "height_rand_a": 3, "height_rand_b": 2},
    "foliage_provider": {"type": "minecraft:simple_state_provider", "state": {
        "Name": "minecraft:jungle_leaves", "Properties": {"distance": "7", "persistent": "false", "waterlogged": "false"}}},
    "foliage_placer": {"type": "minecraft:blob_foliage_placer", "radius": 2, "offset": 0, "height": 4},
    "minimum_size": {"type": "minecraft:two_layers_feature_size", "limit": 1, "lower_size": 0, "upper_size": 1},
    "decorators": []}})
w(f"data/{NS}/worldgen/placed_feature/rubber_tree.json", {"feature": f"{NS}:rubber_tree", "placement": [
    {"type": "minecraft:rarity_filter", "chance": 3}, {"type": "minecraft:in_square"},
    {"type": "minecraft:surface_water_depth_filter", "max_water_depth": 0},
    {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR"}, {"type": "minecraft:biome"},
    {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:would_survive",
                                                              "state": {"Name": "minecraft:jungle_sapling", "Properties": {"stage": "0"}}}}]})
w(f"data/{NS}/neoforge/biome_modifier/rubber_trees.json", {"type": "neoforge:add_features",
    "biomes": "#c:is_jungle",
    "features": f"{NS}:rubber_tree", "step": "vegetal_decoration"})
print("wrote the rubber tree")
