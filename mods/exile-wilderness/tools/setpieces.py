#!/usr/bin/env python3
"""One set piece each for the biomes the audit found with nothing to look at but their ground cover
(docs/biome-audit.md, 2026-12-11; Ian: "audit all of our other biomes for content"). Every piece is data: a landform
(LandformConfig's shapes), or a flower patch by noise, so nothing here needs a new class.

    python3 setpieces.py --patch    # writes the features and appends them to the biome files that exist now

`biomegen.write_biome` appends them too, so a regenerated biome keeps them. Each lands at the end of its step under an
id of its own, so no biome adds a cycle to the global feature order (#199).
"""
from __future__ import annotations

import json
import pathlib
import sys

from biomegen import NS, i, w
from ringtable import VEGETAL, WATER, flowers, landform, mix, one, patches, placed, scatter

BIOMES = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/data/exile_wilderness/worldgen/biome"

ERRATIC = dict(shape="boulders", radius=(2, 3), height=(1, 2), body=mix(granite=3, diorite=1), inner=one("cobblestone"),
               inner_chance=0.08, dressing=mix(short_grass=3, fern=1), dressing_chance=0.3)


def _state(name: str, props: dict[str, str] | None = None) -> dict:
    s = {"Name": name if ":" in name else f"minecraft:{name}"}
    if props:
        s["Properties"] = props
    return s


def _weighted_states(entries: list[tuple[int, dict]]) -> dict:
    if len(entries) == 1:
        return {"type": "minecraft:simple_state_provider", "state": entries[0][1]}
    return {"type": "minecraft:weighted_state_provider",
            "entries": [{"weight": wt, "data": st} for wt, st in entries]}


def sky_crop_patch(name: str, entries: list[tuple[int, dict]], tries: int, count: int) -> str:
    """Wild sky crops placed ripe on Welkin soil (each try checks air + would_survive for the primary state)."""
    primary = entries[0][1]
    feature = {
        "feature": {"type": "minecraft:simple_block", "config": {"to_place": _weighted_states(entries)}},
        "placement": [{"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:all_of", "predicates": [
            {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
            {"type": "minecraft:would_survive", "state": primary},
        ]}}],
    }
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {
        "type": "minecraft:random_patch",
        "config": {"tries": tries, "xz_spread": 6, "y_spread": 3, "feature": feature},
    })
    return scatter(name, i(name), count)


def welkin_tree(name: str, trunk: str, leaves: list[tuple[int, str]], hang: list[tuple[int, str]],
                base_height: int, rand_a: int, rand_b: int, rarity: int) -> str:
    """A wind-bent Welkin tree: forking pale trunk, flat wind-sheared canopy draped with starmoss/hanging roots."""
    leaf_entries = [(wt, _state(blk, {"distance": "7", "persistent": "false", "waterlogged": "false"}))
                    for wt, blk in leaves]
    hang_entries = [(wt, _state(blk)) for wt, blk in hang]
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {
        "type": "minecraft:tree",
        "config": {
            "ignore_vines": True,
            "force_dirt": False,
            "dirt_provider": one("dirt"),
            "trunk_provider": {"type": "minecraft:simple_state_provider", "state": _state(trunk, {"axis": "y"})},
            "trunk_placer": {
                "type": "minecraft:forking_trunk_placer",
                "base_height": base_height,
                "height_rand_a": rand_a,
                "height_rand_b": rand_b,
            },
            "foliage_provider": _weighted_states(leaf_entries),
            "foliage_placer": {
                "type": "minecraft:acacia_foliage_placer",
                "radius": 2,
                "offset": 0,
            },
            "minimum_size": {
                "type": "minecraft:two_layers_feature_size",
                "limit": 1,
                "lower_size": 0,
                "upper_size": 2,
            },
            "decorators": [{
                "type": "minecraft:attached_to_leaves",
                "probability": 0.28,
                "exclusion_radius_xz": 1,
                "exclusion_radius_y": 0,
                "required_empty_blocks": 1,
                "directions": ["down"],
                "block_provider": _weighted_states(hang_entries),
            }],
        },
    })
    return placed(name, i(name), [
        {"type": "minecraft:rarity_filter", "chance": rarity},
        {"type": "minecraft:in_square"},
        {"type": "minecraft:surface_water_depth_filter", "max_water_depth": 0},
        {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR"},
        {"type": "minecraft:block_predicate_filter", "predicate": {
            "type": "minecraft:would_survive",
            "state": _state("birch_sapling", {"stage": "0"}),
        }},
        {"type": "minecraft:biome"},
    ])


CLOUDCOTTON = _state("exile_wilderness:cloudcotton", {"age": "7"})
SUNMELON = _state("exile_wilderness:sunmelon", {"age": "7"})
STORMBLOOM = _state("exile_core:stormbloom", {"bloom": "bud"})


def pieces() -> dict[str, list[tuple[int, str]]]:
    """biome -> [(step, placed feature id)]; calling it writes the features' files."""
    return {
        # Drifts of one flower colour at a time, wide enough to see from a hill, instead of an even speckle.
        "hay_meads": [(VEGETAL, flowers("meads_drifts", patches(1661, "oxeye_daisy", "cornflower", "poppy",
                                                               "dandelion", "oxeye_daisy", scale=0.012), 96, 6))],
        # Earth pillars where the loess has stood up in the rain: silt columns, turf on a few tops.
        "loess_bluffs": [(VEGETAL, landform("loess_pillars", 6, shape="column", radius=(2, 4), height=(5, 11),
                                            body=one("immersive_weathering:silt"), inner=one("grass_block"),
                                            inner_chance=0.4))],
        # Erratics the ice left on the steppe, and the old tusks the steppe is named for.
        "tusk_steppe": [(VEGETAL, landform("steppe_erratic", 5, **ERRATIC)),
                        (VEGETAL, landform("steppe_tusks", 10, shape="log", radius=(2, 3), height=1,
                                           body=one("bone_block"), inner=one("bone_block"), inner_chance=0.0,
                                           dressing=mix(short_grass=3, dead_bush=1), dressing_chance=0.3))],
        "polygon_tundra": [(VEGETAL, landform("tundra_erratic", 7, **ERRATIC))],
        "krummholz": [(VEGETAL, landform("krummholz_erratic", 6, **ERRATIC))],
        "gorse_common": [(VEGETAL, landform("common_erratic", 9, **ERRATIC))],
        # Frost-split needles of rock standing out of the scree.
        "summit_scree": [(VEGETAL, landform("scree_needles", 4, shape="column", radius=(2, 3), height=(6, 14),
                                            body=mix(stone=3, andesite=1, tuff=1), inner=one("snow_block"),
                                            inner_chance=0.5))],
        # The Welkin's own flora (#3393): wild sky crops, wind-bent Welkin trees draped with starmoss, and island landforms.
        "welkin": [
            (VEGETAL, welkin_tree("welkin_krummholz", "stripped_birch_log",
                                  [(2, "birch_leaves"), (1, "azalea_leaves")],
                                  [(1, "exile_wilderness:starmoss")],
                                  base_height=3, rand_a=1, rand_b=1, rarity=8)),
            (VEGETAL, sky_crop_patch("welkin_cloudcotton", [(1, CLOUDCOTTON)], tries=28, count=2)),
        ],
        "sky_isle": [
            (VEGETAL, welkin_tree("welkin_sky_tree", "birch_log",
                                  [(2, "birch_leaves"), (2, "azalea_leaves"), (1, "flowering_azalea_leaves")],
                                  [(2, "exile_wilderness:starmoss"), (1, "hanging_roots")],
                                  base_height=5, rand_a=2, rand_b=2, rarity=3)),
            (VEGETAL, sky_crop_patch("sky_isle_crops", [(3, CLOUDCOTTON), (2, SUNMELON)], tries=40, count=4)),
        ],
        "bloom_isle": [
            (VEGETAL, flowers("bloom_drifts", patches(1610, "allium", "pink_tulip", "oxeye_daisy",
                                                      "azure_bluet", "lilac", scale=0.02), 64, 4)),
            (VEGETAL, welkin_tree("welkin_bloom_tree", "cherry_log",
                                  [(3, "flowering_azalea_leaves"), (2, "cherry_leaves")],
                                  [(1, "exile_wilderness:starmoss")],
                                  base_height=4, rand_a=2, rand_b=2, rarity=4)),
            (VEGETAL, sky_crop_patch("bloom_isle_crops", [(3, SUNMELON), (1, CLOUDCOTTON)], tries=44, count=5)),
        ],
        "sky_fen": [
            (VEGETAL, landform("sky_fen_pool", 2, shape="bowl", radius=(2, 4), height=(1, 2),
                               body=one("moss_block"), inner=one("mud"), fluid=WATER,
                               dressing=mix(short_grass=3, fern=1), dressing_chance=0.4)),
            (VEGETAL, welkin_tree("welkin_fen_tree", "mangrove_log",
                                  [(2, "azalea_leaves"), (1, "mangrove_leaves")],
                                  [(2, "hanging_roots"), (1, "exile_wilderness:starmoss")],
                                  base_height=4, rand_a=2, rand_b=1, rarity=4)),
            (VEGETAL, sky_crop_patch("sky_fen_cloudcotton", [(1, CLOUDCOTTON)], tries=36, count=4)),
        ],
        "gale_isle": [
            (VEGETAL, landform("gale_calcite", 3, shape="boulders", radius=(1, 3), height=(1, 3),
                               body=one("calcite"), inner=one("diorite"), inner_chance=0.1)),
            (VEGETAL, sky_crop_patch("gale_isle_stormbloom", [(3, STORMBLOOM), (1, CLOUDCOTTON)], tries=36, count=4)),
        ],
    }


_CACHE: dict[str, list[tuple[int, str]]] | None = None


def apply(name: str, features: list) -> list:
    """The biome's feature steps with its set pieces appended at the end of their steps."""
    global _CACHE
    if _CACHE is None:
        _CACHE = pieces()
    for step, fid in _CACHE.get(name, []):
        while len(features) <= step:
            features.append([])
        if fid not in features[step]:
            features[step].append(fid)
    return features


def patch() -> None:
    table = pieces()
    for name in table:
        path = BIOMES / f"{name}.json"
        if not path.exists():
            print("no biome", name)
            continue
        data = json.loads(path.read_text())
        data["features"] = apply(name, data["features"])
        path.write_text(json.dumps(data, indent=2) + "\n")
    print(sum(len(v) for v in table.values()), "set pieces in", len(table), "biomes")


if __name__ == "__main__":
    if "--patch" in sys.argv:
        patch()
    else:
        print(__doc__)
