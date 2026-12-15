#!/usr/bin/env python3
"""Generate seafloor landforms and dive tour stops for Sargasso and Trench (#3394).

Mirrors the offline-only additions without needing a Minecraft 1.21.1 client jar
(unlike full gen_sea_biomes.py). Keep gen_sea_biomes.py updated alongside this script.

Usage:
    python3 mods/exile-wilderness/tools/gen_sea_finds.py           # write files
    python3 mods/exile-wilderness/tools/gen_sea_finds.py --check   # verify files match
"""
from __future__ import annotations

import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[3]
WILD = ROOT / "mods/exile-wilderness/src/main/resources/data/exile_wilderness"
TOUR = ROOT / "mods/exile-lens/tours/sea-biomes.json"
STEP_VEGETAL = 9


def uniform(lo: int, hi: int) -> dict:
    return {"type": "minecraft:uniform", "min_inclusive": lo, "max_inclusive": hi}


def state(name: str) -> dict:
    return {"Name": name if ":" in name else f"minecraft:{name}"}


def simple(name: str) -> dict:
    return {"type": "minecraft:simple_state_provider", "state": state(name)}


def weighted(entries: list[tuple[int, str]]) -> dict:
    return {
        "type": "minecraft:weighted_state_provider",
        "entries": [{"weight": w, "data": state(n)} for w, n in entries],
    }


def landform_cfg(
    *,
    shape: str,
    radius: tuple[int, int],
    height: tuple[int, int],
    body: dict,
    inner: dict,
    inner_chance: float,
) -> dict:
    return {
        "type": "exile_wilderness:landform",
        "config": {
            "shape": shape,
            "radius": uniform(*radius),
            "height": uniform(*height),
            "body": body,
            "inner": inner,
            "inner_chance": inner_chance,
        },
    }


def placed_seafloor(name: str, chance: int) -> dict:
    return {
        "feature": f"exile_wilderness:{name}",
        "placement": [
            {"type": "minecraft:rarity_filter", "chance": chance},
            {"type": "minecraft:in_square"},
            {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG"},
            {
                "type": "minecraft:block_predicate_filter",
                "predicate": {"type": "minecraft:matching_fluids", "fluids": "minecraft:water"},
            },
            {"type": "minecraft:biome"},
        ],
    }


SEA_FEATURES: dict[str, list[tuple[str, int, dict]]] = {
    # The Vent Field's ore (docs/oceans.md): its design row says the sulphides are the floor's to mine, and nothing
    # held any. Mounds of vent rock with copper and zinc ore in their cracks, under water the smokers boil.
    "vent_field": [
        (
            "vent_field_sulphide_mound",
            2,
            landform_cfg(
                shape="boulders",
                radius=(2, 4),
                height=(2, 5),
                body=weighted([(3, "minecraft:tuff"), (2, "minecraft:smooth_basalt"), (1, "minecraft:basalt")]),
                inner=weighted([(3, "minecraft:copper_ore"), (2, "create:zinc_ore"), (1, "minecraft:magma_block")]),
                inner_chance=0.3,
            ),
        ),
    ],
    # The Kelp Forest's holdfast rocks: the boulders the giant kelp grips, clay in their cracks.
    "kelp_forest": [
        (
            "kelp_forest_holdfast_rocks",
            3,
            landform_cfg(
                shape="boulders",
                radius=(2, 3),
                height=(1, 3),
                body=weighted([(2, "minecraft:stone"), (2, "minecraft:mossy_cobblestone"), (1, "minecraft:andesite")]),
                inner=simple("minecraft:clay"),
                inner_chance=0.2,
            ),
        ),
    ],
    "sargasso": [
        (
            "sargasso_ballast_mound",
            3,
            landform_cfg(
                shape="boulders",
                radius=(2, 4),
                height=(2, 4),
                body=weighted([(2, "minecraft:mossy_cobblestone"), (1, "minecraft:prismarine"), (1, "minecraft:dark_oak_log")]),
                inner=weighted([(2, "minecraft:prismarine_bricks"), (1, "minecraft:sea_lantern")]),
                inner_chance=0.25,
            ),
        ),
        (
            "sargasso_weed_pillar",
            4,
            landform_cfg(
                shape="column",
                radius=(2, 3),
                height=(5, 10),
                body=weighted([(2, "minecraft:prismarine"), (2, "minecraft:dark_prismarine")]),
                inner=simple("minecraft:sea_lantern"),
                inner_chance=0.25,
            ),
        ),
    ],
    "trench": [
        (
            "trench_cold_seep",
            3,
            landform_cfg(
                shape="column",
                radius=(2, 4),
                height=(4, 9),
                body=weighted([(2, "minecraft:basalt"), (2, "minecraft:smooth_basalt"), (1, "minecraft:cobbled_deepslate")]),
                inner=weighted([(2, "minecraft:magma_block"), (1, "minecraft:gilded_blackstone")]),
                inner_chance=0.35,
            ),
        ),
        (
            "trench_abyssal_ribs",
            4,
            landform_cfg(
                shape="arch",
                radius=(4, 6),
                height=(5, 8),
                body=weighted([(3, "minecraft:bone_block"), (1, "minecraft:cobbled_deepslate")]),
                inner=weighted([(2, "minecraft:gilded_blackstone"), (1, "minecraft:sea_lantern")]),
                inner_chance=0.25,
            ),
        ),
    ],
}


def _place_stop(name: str, structure: str, view: str) -> dict:
    return {
        "name": name,
        "phases": [
            {"commands": [f"@structure exile_wilderness:{structure} 64"], "wait_ticks": 240},
            {"commands": [view]},
        ],
    }


DIVE_STOPS: dict[str, dict] = {
    # The places at sea and on the coast (docs/oceans.md), each after its biome's low stop.
    "kelp-forest-low": _place_stop("kelp-forest-raft", "kelp_cutters_raft", "@ground 10 6 30"),
    "shoals-low": _place_stop("shoals-weir", "fish_weir", "@ground 14 12 40"),
    "ice-shelf-low": _place_stop("ice-shelf-camp", "ice_fishers_camp", "@ground 9 5 25"),
    "vent-field-low": _place_stop("vent-field-bell", "sunk_bell", "@ground -24 30 20"),
    "tidal-flats-low": _place_stop("tidal-flats-stage", "clam_diggers_stage", "@ground 9 5 25"),
    "salt-marsh-low": _place_stop("salt-marsh-pit", "glasswort_burners_pit", "@ground 9 6 35"),
    "black-sand-coast-low": _place_stop("black-sand-coast-sluice", "iron_sand_sluice", "@ground 9 6 35"),
    "trench-low": {
        "name": "trench-dive",
        "phases": [
            {"commands": ["@structure exile_wilderness:trench_whale_cache 64"], "wait_ticks": 240},
            {"commands": ["@ground -28 35 25"]},
        ],
    },
    "sargasso-low": {
        "name": "sargasso-dive",
        "phases": [
            {"commands": ["@structure exile_wilderness:sargasso_drift_wreck 64"], "wait_ticks": 240},
            {"commands": ["@ground -12 35 20"]},
        ],
    },
}


def render(data: dict) -> str:
    return json.dumps(data, indent=2) + "\n"


def updated_biome(biome: str, ids: list[str]) -> str:
    path = WILD / f"worldgen/biome/{biome}.json"
    data = json.loads(path.read_text())
    features: list[list[str]] = data.get("features", [])
    while len(features) <= STEP_VEGETAL:
        features.append([])
    for fid in ids:
        full = f"exile_wilderness:{fid}"
        if full not in features[STEP_VEGETAL]:
            features[STEP_VEGETAL].append(full)
    data["features"] = features
    return render(data)


def updated_tour() -> str:
    data = json.loads(TOUR.read_text())
    dive_names = {s["name"] for s in DIVE_STOPS.values()}
    new_stops = []
    for stop in data["stops"]:
        if stop["name"] in dive_names:
            continue
        new_stops.append(stop)
        if stop["name"] in DIVE_STOPS:
            new_stops.append(DIVE_STOPS[stop["name"]])
    data["stops"] = new_stops
    return render(data)


def expected_files() -> dict[pathlib.Path, str]:
    out: dict[pathlib.Path, str] = {}
    for biome, specs in SEA_FEATURES.items():
        ids = []
        for fid, chance, cfg in specs:
            out[WILD / f"worldgen/configured_feature/{fid}.json"] = render(cfg)
            out[WILD / f"worldgen/placed_feature/{fid}.json"] = render(placed_seafloor(fid, chance))
            ids.append(fid)
        out[WILD / f"worldgen/biome/{biome}.json"] = updated_biome(biome, ids)
    out[TOUR] = updated_tour()
    return out


def main() -> int:
    check = "--check" in sys.argv[1:]
    desired = expected_files()
    diffs = []
    for path, content in desired.items():
        cur = path.read_text() if path.exists() else None
        if cur != content:
            if check:
                diffs.append(str(path.relative_to(ROOT)))
            else:
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(content)
    if check:
        if diffs:
            print("gen_sea_finds.py --check failed; out of sync:")
            for d in diffs:
                print(f"  {d}")
            return 1
        print(f"gen_sea_finds.py --check: {len(desired)} files up to date")
        return 0
    print(f"gen_sea_finds.py: wrote {len(desired)} files")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
