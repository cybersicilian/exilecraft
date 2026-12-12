#!/usr/bin/env python3
"""Generate Act 10 Reach set pieces, Strikefields fulgurium ore, and per-Reach Lens tours (#3392).

Usage:
    python3 mods/exile-frontier/tools/gen_reach_setpieces.py           # write files
    python3 mods/exile-frontier/tools/gen_reach_setpieces.py --check   # verify files match generator output
"""
from __future__ import annotations

import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[3]
FRONTIER = ROOT / "mods/exile-frontier/src/main/resources/data/exile_frontier"
TOURS = ROOT / "mods/exile-lens/tours"

# Standard Minecraft generation step indices: 6 = UNDERGROUND_ORES, 9 = VEGETAL_DECORATION.
STEP_ORES = 6
STEP_SETPIECES = 9


def uniform(lo: int, hi: int) -> dict:
    return {"type": "minecraft:uniform", "min_inclusive": lo, "max_inclusive": hi}


def state(name: str, props: dict[str, str] | None = None) -> dict:
    s: dict = {"Name": name if ":" in name else f"minecraft:{name}"}
    if props:
        s["Properties"] = props
    return s


def simple(name: str, props: dict[str, str] | None = None) -> dict:
    return {"type": "minecraft:simple_state_provider", "state": state(name, props)}


def weighted(entries: list[tuple[int, str]]) -> dict:
    return {
        "type": "minecraft:weighted_state_provider",
        "entries": [{"weight": w, "data": state(n)} for w, n in entries],
    }


def landform_cfg(
    *,
    shape: str,
    radius: int | tuple[int, int],
    height: int | tuple[int, int],
    body: dict,
    inner: dict,
    inner_chance: float = 0.25,
    rim: int | None = None,
    fluid: dict | None = None,
    dressing: dict | None = None,
    dressing_chance: float | None = None,
) -> dict:
    cfg: dict = {
        "shape": shape,
        "radius": radius if isinstance(radius, int) else uniform(*radius),
        "height": height if isinstance(height, int) else uniform(*height),
    }
    if rim is not None:
        cfg["rim"] = rim
    cfg["body"] = body
    cfg["inner"] = inner
    if fluid is not None:
        cfg["fluid"] = fluid
    if dressing is not None:
        cfg["dressing"] = dressing
        cfg["dressing_chance"] = 0.3 if dressing_chance is None else dressing_chance
    cfg["inner_chance"] = inner_chance
    return {"type": "exile_wilderness:landform", "config": cfg}


def placed_landform(name: str, chance: int) -> dict:
    return {
        "feature": f"exile_frontier:{name}",
        "placement": [
            {"type": "minecraft:rarity_filter", "chance": chance},
            {"type": "minecraft:in_square"},
            {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
            {"type": "minecraft:biome"},
        ],
    }


def fulgurium_ore_configured() -> dict:
    return {
        "type": "minecraft:ore",
        "config": {
            "size": 5,
            "discard_chance_on_air_exposure": 0.0,
            "targets": [
                {
                    "target": {"predicate_type": "minecraft:block_match", "block": "minecraft:stone"},
                    "state": {"Name": "exile_frontier:fulgurium_ore"},
                }
            ],
        },
    }


def fulgurium_ore_placed() -> dict:
    return {
        "feature": "exile_frontier:fulgurium_ore",
        "placement": [
            {"type": "minecraft:count", "count": 8},
            {"type": "minecraft:in_square"},
            {
                "type": "minecraft:height_range",
                "height": {
                    "type": "minecraft:uniform",
                    "min_inclusive": {"absolute": 44},
                    "max_inclusive": {"absolute": 56},
                },
            },
            {"type": "minecraft:biome"},
        ],
    }


LAVA = state("minecraft:lava", {"level": "0"})

SETPIECES: dict[str, list[tuple[str, int, dict]]] = {
    "glassmelt": [
        (
            "glassmelt_magma_vent",
            3,
            landform_cfg(
                shape="vents",
                radius=(4, 7),
                height=(2, 4),
                body=weighted([(3, "minecraft:basalt"), (2, "minecraft:blackstone")]),
                inner=simple("minecraft:magma_block"),
                inner_chance=0.35,
                fluid=LAVA,
                dressing=simple("minecraft:tinted_glass"),
                dressing_chance=0.25,
            ),
        ),
        (
            "glassmelt_slag_bowl",
            4,
            landform_cfg(
                shape="bowl",
                radius=(4, 7),
                height=(1, 2),
                rim=1,
                body=weighted([(3, "minecraft:tinted_glass"), (1, "minecraft:obsidian")]),
                inner=simple("minecraft:magma_block"),
                inner_chance=0.4,
                fluid=LAVA,
            ),
        ),
        (
            "glassmelt_crucible_arch",
            5,
            landform_cfg(
                shape="arch",
                radius=(4, 7),
                height=(5, 8),
                body=weighted([(3, "minecraft:polished_blackstone"), (2, "minecraft:basalt")]),
                inner=simple("minecraft:tinted_glass"),
                inner_chance=0.3,
                dressing=simple("minecraft:magma_block"),
                dressing_chance=0.2,
            ),
        ),
    ],
    "long_noon": [
        (
            "long_noon_prism_spire",
            3,
            landform_cfg(
                shape="column",
                radius=(2, 4),
                height=(6, 12),
                body=weighted([(2, "minecraft:calcite"), (2, "minecraft:smooth_quartz"), (1, "minecraft:quartz_pillar")]),
                inner=simple("minecraft:amethyst_block"),
                inner_chance=0.35,
                dressing=simple("minecraft:white_stained_glass"),
                dressing_chance=0.25,
            ),
        ),
        (
            "long_noon_mirror_field",
            4,
            landform_cfg(
                shape="terraces",
                radius=(4, 7),
                height=(2, 3),
                body=weighted([(3, "minecraft:smooth_quartz"), (2, "minecraft:calcite")]),
                inner=weighted([(2, "minecraft:white_stained_glass"), (1, "minecraft:glass")]),
                inner_chance=0.7,
            ),
        ),
        (
            "long_noon_sun_arch",
            5,
            landform_cfg(
                shape="arch",
                radius=(4, 7),
                height=(6, 9),
                body=weighted([(3, "minecraft:smooth_quartz"), (2, "minecraft:calcite")]),
                inner=simple("minecraft:sea_lantern"),
                inner_chance=0.2,
                dressing=simple("minecraft:white_stained_glass"),
                dressing_chance=0.25,
            ),
        ),
    ],
    "stillwork": [
        (
            "stillwork_clockwork_ring",
            3,
            landform_cfg(
                shape="ring",
                radius=(4, 6),
                height=1,
                body=weighted([(2, "minecraft:copper_block"), (2, "minecraft:waxed_cut_copper"), (1, "minecraft:waxed_oxidized_copper")]),
                inner=weighted([(2, "create:cogwheel"), (1, "minecraft:polished_deepslate")]),
                inner_chance=0.45,
                dressing=simple("create:large_cogwheel"),
                dressing_chance=0.2,
            ),
        ),
        (
            "stillwork_pendulum_arch",
            4,
            landform_cfg(
                shape="arch",
                radius=(4, 7),
                height=(6, 10),
                body=weighted([(3, "minecraft:deepslate_bricks"), (2, "minecraft:waxed_weathered_cut_copper")]),
                inner=simple("minecraft:copper_block"),
                inner_chance=0.25,
                dressing=simple("minecraft:chain"),
                dressing_chance=0.25,
            ),
        ),
        (
            "stillwork_seized_column",
            5,
            landform_cfg(
                shape="column",
                radius=(2, 4),
                height=(5, 10),
                body=weighted([(2, "minecraft:waxed_weathered_copper"), (2, "minecraft:polished_deepslate"), (1, "minecraft:copper_block")]),
                inner=weighted([(2, "create:brass_block"), (1, "minecraft:deepslate_tiles")]),
                inner_chance=0.3,
                dressing=simple("create:copper_casing"),
                dressing_chance=0.2,
            ),
        ),
    ],
    "strikefields": [
        (
            "strikefields_coil_spire",
            3,
            landform_cfg(
                shape="column",
                radius=(2, 4),
                height=(6, 12),
                body=weighted([(2, "minecraft:copper_block"), (2, "minecraft:cut_copper"), (1, "minecraft:oxidized_copper")]),
                inner=simple("minecraft:weathered_copper"),
                inner_chance=0.35,
                dressing=simple("minecraft:lightning_rod"),
                dressing_chance=0.4,
            ),
        ),
        (
            "strikefields_strike_glass",
            4,
            landform_cfg(
                shape="boulders",
                radius=(2, 4),
                height=(2, 4),
                body=weighted([(2, "minecraft:cyan_stained_glass"), (2, "minecraft:black_stained_glass"), (1, "minecraft:tuff")]),
                inner=simple("minecraft:amethyst_block"),
                inner_chance=0.2,
                dressing=simple("minecraft:lightning_rod"),
                dressing_chance=0.15,
            ),
        ),
        (
            "strikefields_arc_crater",
            5,
            landform_cfg(
                shape="bowl",
                radius=(3, 6),
                height=1,
                rim=1,
                body=weighted([(2, "minecraft:tuff"), (2, "minecraft:oxidized_copper")]),
                inner=weighted([(2, "minecraft:black_stained_glass"), (1, "minecraft:cyan_stained_glass")]),
                inner_chance=0.45,
                dressing=simple("minecraft:lightning_rod"),
                dressing_chance=0.2,
            ),
        ),
    ],
}

REACH_META = {
    "glassmelt": ("Glassmelt", "6000", "tinted-glass crust over magma with vents"),
    "long_noon": ("Long Noon", "6000", "mirror fields and prism spires"),
    "stillwork": ("Stillwork", "6000", "stopped clockwork gear rings, pendulum arches and columns"),
    "strikefields": ("Strikefields", "14000", "copper coil spires, strike-glass craters and fulgurium"),
}


def build_tour(reach: str) -> dict:
    title, time_set, desc = REACH_META[reach]
    dim = f"exile_frontier:{reach}"
    points = [
        ("overview", 0.5, 0.5, 22, 35, 25),
        ("north-east", 96.5, 96.5, 10, 140, 15),
        ("south-west", -96.5, 80.5, 8, -45, 10),
        ("east-ridge", 160.5, -80.5, 16, 65, 20),
    ]
    stops = []
    for label, x, z, lift, yaw, pitch in points:
        stops.append(
            {
                "name": f"{reach.replace('_', '-')}-{label}",
                "phases": [
                    {
                        "commands": [f"execute in {dim} run tp @s {x} 85 {z} {yaw} {pitch}"],
                        "wait_ticks": 180,
                    },
                    {
                        "commands": [f"@ground {lift} {yaw} {pitch}"],
                    },
                ],
            }
        )
    return {
        "_comment": f"Act 10 Reach tour for {title} ({desc}; #3392). Generated by mods/exile-frontier/tools/gen_reach_setpieces.py.",
        "render_distance": 16,
        "wait_ticks": 200,
        "setup": [
            "gamemode spectator",
            "gamerule doDaylightCycle false",
            "gamerule doWeatherCycle false",
            "gamerule doMobSpawning false",
            f"time set {time_set}",
            "weather clear",
        ],
        "stops": stops,
    }


def render_json(data: dict) -> str:
    return json.dumps(data, indent=2) + "\n"


def update_biome(path: pathlib.Path, extra_ores: list[str], landforms: list[str]) -> str:
    data = json.loads(path.read_text())
    features: list[list[str]] = data.get("features", [])
    while len(features) <= STEP_SETPIECES:
        features.append([])
    for ore in extra_ores:
        if ore not in features[STEP_ORES]:
            features[STEP_ORES].append(ore)
    # Replace prior Reach set-piece landforms idempotently while keeping any unrelated step-9 features
    reach_prefix = "exile_frontier:" + path.stem + "_"
    step9 = [f for f in features[STEP_SETPIECES] if not f.startswith(reach_prefix)]
    step9.extend(f"exile_frontier:{name}" for name in landforms)
    features[STEP_SETPIECES] = step9
    data["features"] = features
    return render_json(data)


def expected_files() -> dict[pathlib.Path, str]:
    files: dict[pathlib.Path, str] = {}

    # Strikefields dimension features toggle + fulgurium ore
    sf_dim_path = FRONTIER / "dimension/strikefields.json"
    sf_dim = json.loads(sf_dim_path.read_text())
    sf_dim["generator"]["settings"]["features"] = True
    files[sf_dim_path] = render_json(sf_dim)
    files[FRONTIER / "worldgen/configured_feature/fulgurium_ore.json"] = render_json(fulgurium_ore_configured())
    files[FRONTIER / "worldgen/placed_feature/fulgurium_ore.json"] = render_json(fulgurium_ore_placed())

    for reach, specs in SETPIECES.items():
        landforms = []
        for name, chance, cfg in specs:
            files[FRONTIER / f"worldgen/configured_feature/{name}.json"] = render_json(cfg)
            files[FRONTIER / f"worldgen/placed_feature/{name}.json"] = render_json(placed_landform(name, chance))
            landforms.append(name)
        extra_ores = ["exile_frontier:fulgurium_ore"] if reach == "strikefields" else []
        files[FRONTIER / f"worldgen/biome/{reach}.json"] = update_biome(
            FRONTIER / f"worldgen/biome/{reach}.json", extra_ores, landforms
        )
        tour_slug = reach.replace("_", "-")
        files[TOURS / f"reach-{tour_slug}.json"] = render_json(build_tour(reach))

    return files


def main() -> int:
    check = "--check" in sys.argv[1:]
    desired = expected_files()
    diffs = []
    for path, content in desired.items():
        current = path.read_text() if path.exists() else None
        if current != content:
            if check:
                diffs.append(str(path.relative_to(ROOT)))
            else:
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(content)
    if check:
        if diffs:
            print("gen_reach_setpieces.py --check failed; out of sync:")
            for d in diffs:
                print(f"  {d}")
            return 1
        print(f"gen_reach_setpieces.py --check: {len(desired)} files up to date")
        return 0
    print(f"gen_reach_setpieces.py: wrote {len(desired)} files")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
