#!/usr/bin/env python3
"""Give the Aether's four biomes distinct set pieces and functional deposits (#3404; docs/biome-audit.md).

Writes configured features, placed features, and mod_loaded-guarded NeoForge biome modifiers under
mods/exile-wilderness/src/main/resources/data/exile_wilderness/.../aether/ so none of the Aether's
biome files need to be replaced and each of the four biomes scores at least D=1 and F=1.

    python3 mods/exile-wilderness/tools/gen_aether_biomes.py          # write files
    python3 mods/exile-wilderness/tools/gen_aether_biomes.py --check  # verify up to date
"""
from __future__ import annotations

import json
import pathlib
import sys

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from biomegen import NS, ROOT, feature_conditions, i  # noqa: E402
from ringtable import LOCAL, VEGETAL, mix, one, span  # noqa: E402

STEPS = [
    "raw_generation", "lakes", "local_modifications", "underground_structures", "surface_structures",
    "strongholds", "underground_ores", "underground_decoration", "fluid_springs", "vegetal_decoration",
    "top_layer_modification",
]
DIR = "aether"
AETHER_COND = [{"type": "neoforge:mod_loaded", "modid": "aether"}]


def landform_files(name: str, rarity: int, biome: str, step: int, **config) -> dict[pathlib.Path, dict]:
    cfg = dict(config)
    for k in ("radius", "height", "rim"):
        if k in cfg:
            cfg[k] = span(cfg[k])
    fid = f"{DIR}/{name}"
    full_id = i(fid)
    base = ROOT / f"data/{NS}"
    return {
        base / f"worldgen/configured_feature/{fid}.json": {
            **feature_conditions(cfg, "aether"),
            "type": f"{NS}:landform",
            "config": cfg,
        },
        base / f"worldgen/placed_feature/{fid}.json": {
            **feature_conditions(cfg, "aether"),
            "feature": full_id,
            "placement": [
                {"type": "minecraft:rarity_filter", "chance": rarity},
                {"type": "minecraft:in_square"},
                {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
                {"type": "minecraft:surface_water_depth_filter", "max_water_depth": 0},
                {"type": "minecraft:biome"},
            ],
        },
        base / f"neoforge/biome_modifier/{fid}.json": {
            "neoforge:conditions": AETHER_COND,
            "type": "neoforge:add_features",
            "biomes": biome,
            "features": full_id,
            "step": STEPS[step],
        },
    }


def build_files() -> dict[pathlib.Path, dict]:
    specs = [
        # ---- Skyroot Meadow: quicksoil drifts, wildflower rings, exposed ambrosium fuel seams ----
        ("meadow_quicksoil_drift", 7, "aether:skyroot_meadow", LOCAL, dict(
            shape="bowl", radius=(4, 7), height=1,
            body=mix(aether__quicksoil=3, aether__aether_grass_block=1),
            inner=one("aether:quicksoil"),
            dressing=mix(aether__white_flower=3, aether__purple_flower=2), dressing_chance=0.35,
        )),
        ("meadow_flower_ring", 10, "aether:skyroot_meadow", VEGETAL, dict(
            shape="ring", radius=(3, 5), height=1,
            body=one("aether:aether_grass_block"),
            inner=one("aether:quicksoil"), inner_chance=0.25,
            dressing=mix(aether__white_flower=3, aether__purple_flower=3, aether__berry_bush=1), dressing_chance=0.75,
        )),
        ("meadow_ambrosium_deposit", 8, "aether:skyroot_meadow", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(aether__holystone=4, aether__mossy_holystone=1),
            inner=one("aether:ambrosium_ore"), inner_chance=0.24,
        )),
        # ---- Skyroot Grove: fallen skyroot deadfall, mossy holystone boulders, shaded icestone veins ----
        ("grove_fallen_skyroot", 6, "aether:skyroot_grove", VEGETAL, dict(
            shape="log", radius=(3, 5), height=1,
            body=mix(aether__skyroot_log=3, aether__stripped_skyroot_log=1),
            inner=one("minecraft:moss_block"), inner_chance=0.2,
            dressing=mix(minecraft__moss_carpet=4, aether__purple_flower=1), dressing_chance=0.45,
        )),
        ("grove_mossy_boulders", 6, "aether:skyroot_grove", LOCAL, dict(
            shape="boulders", radius=(2, 4), height=(1, 3),
            body=mix(aether__mossy_holystone=3, aether__holystone=1),
            inner=one("minecraft:moss_block"), inner_chance=0.15,
            dressing=one("minecraft:moss_carpet"), dressing_chance=0.35,
        )),
        ("grove_icestone_vein", 9, "aether:skyroot_grove", LOCAL, dict(
            shape="bowl", radius=(3, 5), height=(1, 2),
            body=mix(aether__mossy_holystone=2, aether__holystone=2),
            inner=one("aether:icestone"), inner_chance=0.35,
        )),
        # ---- Skyroot Woodland: berry thickets, golden oak windfalls, weathered zanite outcrops ----
        ("woodland_berry_thicket", 7, "aether:skyroot_woodland", VEGETAL, dict(
            shape="hedge", radius=(3, 5), height=(1, 2),
            body=mix(aether__skyroot_leaves=3, aether__berry_bush=2),
            inner=one("aether:aether_dirt"), inner_chance=0.25,
            dressing=mix(aether__berry_bush=3, aether__white_flower=1), dressing_chance=0.4,
        )),
        ("woodland_golden_windfall", 9, "aether:skyroot_woodland", VEGETAL, dict(
            shape="log", radius=(3, 5), height=1,
            body=mix(aether__golden_oak_log=2, aether__skyroot_log=1),
            inner=one("aether:aether_dirt"), inner_chance=0.15,
            dressing=mix(aether__berry_bush=2, aether__white_flower=2), dressing_chance=0.35,
        )),
        ("woodland_zanite_deposit", 9, "aether:skyroot_woodland", LOCAL, dict(
            shape="column", radius=(2, 3), height=(3, 5),
            body=mix(aether__holystone=4, aether__mossy_holystone=1),
            inner=one("aether:zanite_ore"), inner_chance=0.20,
        )),
        # ---- Skyroot Forest: mossy holystone canopy arches, aercloud-capped pillars, gravitite ore outcrops ----
        ("forest_holystone_arch", 18, "aether:skyroot_forest", LOCAL, dict(
            shape="arch", radius=(4, 7), height=(5, 9),
            body=mix(aether__holystone=3, aether__mossy_holystone=2),
            inner=one("aether:mossy_holystone"), inner_chance=0.15,
            dressing=mix(aether__skyroot_leaves=2, aether__crystal_leaves=1), dressing_chance=0.3,
        )),
        ("forest_cloud_pillars", 10, "aether:skyroot_forest", LOCAL, dict(
            shape="column", radius=(2, 3), height=(5, 9),
            body=mix(aether__holystone=3, aether__mossy_holystone=1),
            inner=mix(aether__cold_aercloud=3, aether__blue_aercloud=1), inner_chance=0.45,
        )),
        ("forest_gravitite_ore", 11, "aether:skyroot_forest", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(aether__holystone=4, aether__mossy_holystone=1),
            inner=one("aether:gravitite_ore"), inner_chance=0.18,
        )),
    ]
    out: dict[pathlib.Path, dict] = {}
    for name, rarity, biome, step, cfg in specs:
        out.update(landform_files(name, rarity, biome, step, **cfg))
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
        print(f"OK: {len(files)} Aether biome files up to date (4 biomes, 12 features).")
        return 0
    print(f"Wrote {len(files)} files for the 4 Aether biomes.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
