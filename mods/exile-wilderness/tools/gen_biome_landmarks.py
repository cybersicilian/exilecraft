#!/usr/bin/env python3
"""Generate structure, structure_set, biome tag, and Find loot tables for all 32 Exile Wilderness
land-biome landmarks (#3402; docs/biome-audit.md).

    python3 mods/exile-wilderness/tools/gen_biome_landmarks.py          # write files
    python3 mods/exile-wilderness/tools/gen_biome_landmarks.py --check  # verify up to date
"""
import hashlib
import json
import pathlib
import sys

from camp_supplies import stock

ROOT = pathlib.Path(__file__).resolve().parents[1] / "src/main/resources/data/exile_wilderness"

# (landmark_id, biome_id, spacing, separation, loot_items: list[(item_id, weight, min_c, max_c)])
LANDMARKS = [
    ("flint_knappers_pit", "chalk_downs", 22, 8, [
        ("minecraft:flint", 8, 3, 8), ("minecraft:calcite", 6, 2, 6), ("minecraft:bone", 5, 2, 5), ("minecraft:stick", 4, 2, 6),
    ]),
    ("loess_dugout", "loess_bluffs", 24, 8, [
        ("minecraft:clay_ball", 8, 4, 10), ("minecraft:brick", 5, 2, 6), ("minecraft:wheat", 5, 2, 5), ("minecraft:bowl", 4, 1, 2),
    ]),
    ("mammoth_shelter", "tusk_steppe", 26, 9, [
        ("minecraft:bone", 8, 3, 8), ("minecraft:leather", 6, 2, 5), ("minecraft:white_wool", 5, 2, 4), ("minecraft:string", 5, 2, 6),
    ]),
    ("salt_boiler_shed", "saltcrust_flats", 24, 8, [
        ("minecraft:calcite", 7, 3, 8), ("minecraft:charcoal", 6, 2, 6), ("minecraft:glass_bottle", 5, 1, 3), ("minecraft:dried_kelp", 4, 2, 6),
    ]),
    ("charcoal_hearth", "burnt_wood", 24, 8, [
        ("minecraft:charcoal", 9, 4, 10), ("minecraft:coal", 5, 2, 5), ("minecraft:spruce_log", 4, 2, 5), ("minecraft:torch", 4, 2, 6),
    ]),
    ("alpine_bothy", "alpine_tundra", 24, 8, [
        ("minecraft:white_wool", 6, 2, 4), ("minecraft:bread", 6, 1, 3), ("minecraft:coal", 5, 2, 5), ("minecraft:string", 5, 2, 5),
    ]),
    ("bluebell_arbour", "bluebell_wood", 22, 8, [
        ("minecraft:blue_dye", 7, 2, 5), ("minecraft:cornflower", 6, 2, 6), ("minecraft:paper", 5, 2, 4), ("minecraft:honeycomb", 4, 1, 3),
    ]),
    ("inkmakers_bench", "gall_oak_pasture", 24, 8, [
        ("minecraft:ink_sac", 8, 2, 5), ("minecraft:paper", 7, 3, 8), ("minecraft:feather", 6, 2, 5), ("minecraft:glass_bottle", 5, 1, 3),
    ]),
    ("hedgers_stile", "hedgerow_country", 22, 8, [
        ("minecraft:stick", 7, 3, 8), ("minecraft:oak_sapling", 6, 2, 5), ("minecraft:apple", 5, 2, 5), ("minecraft:string", 4, 2, 4),
    ]),
    ("resin_tappers_camp", "pinewood_barrens", 24, 8, [
        ("minecraft:slime_ball", 5, 1, 3), ("minecraft:charcoal", 6, 2, 6), ("minecraft:spruce_sapling", 6, 2, 5), ("minecraft:torch", 5, 2, 6),
    ]),
    ("peat_stack", "sphagnum_hollow", 22, 8, [
        ("minecraft:coal", 6, 2, 6), ("minecraft:clay_ball", 6, 3, 8), ("minecraft:moss_block", 5, 2, 5), ("minecraft:stick", 4, 2, 6),
    ]),
    ("scree_cairn_shelter", "summit_scree", 24, 8, [
        ("minecraft:flint", 7, 2, 6), ("minecraft:raw_iron", 5, 1, 4), ("minecraft:coal", 6, 2, 5), ("minecraft:leather", 4, 1, 3),
    ]),
    ("herbalists_drying_frame", "wildflower_sward", 22, 8, [
        ("minecraft:dandelion", 6, 2, 5), ("minecraft:poppy", 6, 2, 5), ("minecraft:azure_bluet", 6, 2, 5), ("minecraft:string", 5, 2, 5),
    ]),
    ("loggers_sawpit", "windthrow", 22, 8, [
        ("minecraft:oak_planks", 8, 4, 12), ("minecraft:oak_log", 6, 2, 6), ("minecraft:stick", 6, 3, 8), ("minecraft:charcoal", 4, 2, 5),
    ]),
    ("berry_press_shed", "berry_heath", 22, 8, [
        ("minecraft:sweet_berries", 9, 4, 10), ("minecraft:sugar", 5, 2, 5), ("minecraft:glass_bottle", 5, 1, 3), ("minecraft:bowl", 4, 1, 2),
    ]),
    ("einhars_moot_stone", "grove_of_einhar", 20, 7, [
        ("minecraft:flint", 7, 2, 5), ("minecraft:bread", 6, 1, 3), ("minecraft:string", 6, 2, 4), ("minecraft:clay_ball", 5, 2, 6),
    ]),
    ("hay_rick", "hay_meads", 22, 8, [
        ("minecraft:wheat", 9, 4, 10), ("minecraft:wheat_seeds", 6, 3, 8), ("minecraft:bread", 5, 1, 3), ("minecraft:string", 4, 2, 4),
    ]),
    ("windbreak_bivouac", "krummholz", 24, 8, [
        ("minecraft:spruce_log", 6, 2, 5), ("minecraft:coal", 6, 2, 5), ("minecraft:leather", 5, 1, 3), ("minecraft:cooked_mutton", 4, 1, 3),
    ]),
    ("herders_corral", "lichen_woodland", 24, 8, [
        ("minecraft:leather", 7, 2, 5), ("minecraft:lead", 4, 1, 2), ("minecraft:wheat", 6, 2, 6), ("minecraft:white_wool", 5, 2, 4),
    ]),
    ("sluice_rocker", "outwash_plain", 24, 8, [
        ("minecraft:clay_ball", 7, 3, 8), ("minecraft:flint", 6, 2, 6), ("minecraft:raw_copper", 5, 1, 4), ("minecraft:gold_nugget", 4, 2, 6),
    ]),
    ("permafrost_cache", "polygon_tundra", 24, 8, [
        ("minecraft:cooked_beef", 6, 2, 4), ("minecraft:leather", 6, 2, 4), ("minecraft:bone", 5, 2, 5), ("minecraft:coal", 5, 2, 5),
    ]),
    ("stump_hall", "redwood_grove", 24, 8, [
        ("minecraft:spruce_log", 7, 3, 8), ("minecraft:moss_block", 6, 2, 5), ("minecraft:brown_mushroom", 5, 2, 6), ("minecraft:lantern", 3, 1, 2),
    ]),
    ("hot_spring_bathhouse", "smokewater_hollows", 24, 8, [
        ("minecraft:clay_ball", 6, 3, 8), ("minecraft:coal", 6, 2, 5), ("minecraft:glass_bottle", 5, 1, 3), ("minecraft:white_wool", 4, 1, 3),
    ]),
    ("fulgurite_rod", "stormglass_erg", 26, 9, [
        ("minecraft:raw_copper", 7, 2, 6), ("minecraft:glass", 6, 2, 6), ("minecraft:amethyst_shard", 5, 1, 3), ("minecraft:redstone", 4, 2, 6),
    ]),
    ("bone_scavengers_blind", "titans_rest", 26, 9, [
        ("minecraft:bone_block", 7, 2, 5), ("minecraft:amethyst_shard", 5, 1, 4), ("minecraft:raw_iron", 5, 2, 5), ("minecraft:leather", 4, 1, 3),
    ]),
    ("cochineal_arbour", "cactus_forest", 24, 8, [
        ("minecraft:red_dye", 8, 3, 7), ("minecraft:pink_dye", 6, 2, 5), ("minecraft:terracotta", 5, 2, 6), ("minecraft:string", 4, 2, 4),
    ]),
    ("fog_lantern_post", "fogwood", 22, 8, [
        ("minecraft:brown_mushroom", 7, 2, 6), ("minecraft:red_mushroom", 6, 2, 5), ("minecraft:lantern", 4, 1, 2), ("minecraft:glow_lichen", 5, 2, 6),
    ]),
    ("gorse_kiln", "gorse_common", 24, 8, [
        ("minecraft:brick", 8, 3, 8), ("minecraft:clay_ball", 6, 3, 7), ("minecraft:charcoal", 6, 2, 6), ("minecraft:yellow_dye", 5, 2, 5),
    ]),
    ("hurdle_makers_yard", "hazel_coppice", 22, 8, [
        ("minecraft:stick", 8, 4, 10), ("minecraft:oak_fence", 6, 2, 6), ("minecraft:oak_planks", 5, 2, 6), ("minecraft:string", 4, 2, 5),
    ]),
    ("basalt_assay_camp", "obsidian_flows", 26, 9, [
        ("minecraft:obsidian", 6, 1, 3), ("minecraft:raw_iron", 6, 2, 5), ("minecraft:coal", 6, 3, 7), ("minecraft:blaze_powder", 3, 1, 2),
    ]),
    ("cider_press", "orchard_vale", 22, 8, [
        ("minecraft:apple", 9, 4, 10), ("minecraft:sugar", 6, 2, 5), ("minecraft:glass_bottle", 6, 1, 3), ("minecraft:oak_planks", 4, 2, 6),
    ]),
    ("reed_cutters_jetty", "sedgemere", 22, 8, [
        ("minecraft:sugar_cane", 8, 3, 8), ("minecraft:clay_ball", 6, 3, 7), ("minecraft:string", 5, 2, 5), ("minecraft:dried_kelp", 5, 2, 6),
    ]),
    ("sargasso_drift_wreck", "sargasso", 18, 6, [
        ("minecraft:nautilus_shell", 5, 1, 2), ("minecraft:prismarine_shard", 8, 2, 6), ("minecraft:raw_copper", 6, 2, 5), ("minecraft:dried_kelp", 7, 3, 8), ("minecraft:heart_of_the_sea", 1, 1, 1),
    ]),
    ("trench_whale_cache", "trench", 18, 6, [
        ("minecraft:bone_block", 7, 2, 5), ("minecraft:prismarine_crystals", 8, 2, 6), ("minecraft:amethyst_shard", 6, 2, 5), ("minecraft:nautilus_shell", 4, 1, 2), ("minecraft:heart_of_the_sea", 2, 1, 1),
    ]),
    # Places at sea and on the coast (docs/oceans.md; world/landmark/SeaLandmarks.java). A biome given as a list is
    # the tag's values as written (biome ids or #tags), for a place that stands in more than one biome.
    ("kelp_cutters_raft", "kelp_forest", 20, 7, [
        ("minecraft:dried_kelp", 9, 4, 10), ("minecraft:dried_kelp_block", 5, 1, 3), ("minecraft:string", 6, 2, 6), ("minecraft:cod", 5, 1, 3), ("minecraft:glass_bottle", 4, 1, 3),
    ]),
    ("fish_weir", "shoals", 20, 7, [
        ("minecraft:cod", 9, 2, 6), ("minecraft:salmon", 6, 1, 4), ("minecraft:string", 7, 3, 8), ("minecraft:stick", 5, 3, 8), ("minecraft:bone_meal", 4, 2, 5),
    ]),
    ("ice_fishers_camp", "ice_shelf", 22, 8, [
        ("minecraft:salmon", 9, 2, 6), ("minecraft:cod", 5, 1, 3), ("minecraft:string", 6, 2, 5), ("minecraft:leather", 5, 1, 3), ("minecraft:coal", 5, 2, 5), ("minecraft:bone", 4, 2, 4),
    ]),
    ("sunk_bell", "vent_field", 20, 7, [
        ("minecraft:raw_copper", 8, 3, 8), ("minecraft:copper_ingot", 6, 2, 5), ("minecraft:chain", 6, 2, 6), ("minecraft:glass", 4, 1, 3), ("minecraft:prismarine_crystals", 5, 2, 5), ("minecraft:sea_lantern", 2, 1, 1),
    ]),
    ("clam_diggers_stage", "tidal_flats", 22, 8, [
        ("minecraft:clay_ball", 9, 4, 10), ("minecraft:string", 5, 2, 5), ("minecraft:bone_meal", 5, 2, 5), ("minecraft:bowl", 4, 1, 2), ("minecraft:nautilus_shell", 1, 1, 1),
    ]),
    ("glasswort_burners_pit", "salt_marsh", 22, 8, [
        ("minecraft:charcoal", 8, 3, 7), ("minecraft:glass_bottle", 6, 1, 3), ("minecraft:glass", 5, 1, 4), ("minecraft:clay_ball", 5, 2, 6), ("minecraft:bone_meal", 4, 2, 5),
    ]),
    ("iron_sand_sluice", "black_sand_coast", 22, 8, [
        ("minecraft:raw_iron", 8, 2, 6), ("minecraft:iron_nugget", 7, 3, 9), ("minecraft:flint", 5, 2, 5), ("minecraft:spruce_planks", 5, 2, 6), ("minecraft:bowl", 4, 1, 2),
    ]),
    ("lighthouse", ["#minecraft:is_beach", "minecraft:stony_shore"], 40, 14, [
        ("minecraft:coal", 8, 3, 8), ("minecraft:paper", 7, 2, 6), ("minecraft:glass", 5, 2, 5), ("minecraft:copper_ingot", 5, 2, 5), ("minecraft:spyglass", 2, 1, 1), ("minecraft:compass", 2, 1, 1),
    ]),
]


def salt_for(name: str) -> int:
    digest = hashlib.sha256(f"exile_wilderness:biome_landmark:{name}".encode()).digest()
    return int.from_bytes(digest[:4], "big") & 0x7FFFFFFF


def build_files() -> dict[pathlib.Path, dict]:
    out: dict[pathlib.Path, dict] = {}
    for lid, biome, spacing, sep, items in LANDMARKS:
        out[ROOT / f"worldgen/structure/{lid}.json"] = {
            "type": "exile_wilderness:landmark",
            "landmark": lid,
            "biomes": f"#exile_wilderness:has_structure/{lid}",
            "step": "surface_structures",
            "spawn_overrides": {},
            "terrain_adaptation": "none",
        }
        out[ROOT / f"worldgen/structure_set/{lid}.json"] = {
            "structures": [{"structure": f"exile_wilderness:{lid}", "weight": 1}],
            "placement": {
                "type": "exile_wilderness:globe_spread",
                "spacing": spacing,
                "separation": sep,
                "salt": salt_for(lid),
                "globe": "minecraft:overworld",
            },
        }
        out[ROOT / f"tags/worldgen/biome/has_structure/{lid}.json"] = {
            "replace": False,
            "values": list(biome) if isinstance(biome, list) else [f"exile_wilderness:{biome}"],
        }
        entries = [
            {
                "type": "minecraft:item",
                "name": item,
                "weight": w,
                "functions": [
                    {
                        "function": "minecraft:set_count",
                        "count": {"type": "minecraft:uniform", "min": lo, "max": hi},
                    }
                ],
            }
            for item, w, lo, hi in items
        ]
        stock(f"biome_{lid}", {"entries": entries})
        out[ROOT / f"loot_table/chests/biome_{lid}.json"] = {
            "type": "minecraft:chest",
            "pools": [
                {"rolls": {"type": "minecraft:uniform", "min": 2, "max": 4}, "entries": entries},
                {
                    "rolls": 1,
                    "bonus_rolls": 0.0,
                    "entries": [
                        {
                            "type": "exile_commons:coins",
                            "value": {"type": "minecraft:uniform", "min": 1, "max": 4},
                        }
                    ],
                },
            ],
        }
    return out


def main() -> int:
    check = "--check" in sys.argv
    files = build_files()
    stale = []
    for path, payload in sorted(files.items()):
        want = json.dumps(payload, indent=2) + "\n"
        if check:
            if not path.exists() or path.read_text() != want:
                stale.append(path)
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(want)
    if check:
        if stale:
            print(f"OUT OF DATE ({len(stale)} files): {stale[:5]}")
            return 1
        print(f"OK: {len(files)} biome landmark files up to date ({len(LANDMARKS)} landmarks).")
        return 0
    print(f"Wrote {len(files)} files for {len(LANDMARKS)} Wilderness biome landmarks.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
