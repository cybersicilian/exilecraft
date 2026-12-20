#!/usr/bin/env python3
"""Give Twilight Forest (Act 5) and The Sift (Act 6) thin biomes distinct set pieces,
resources of their own, and Twilight Forest air rows (#3407; docs/biome-audit.md).

- `--features` (default): writes configured features, placed features, and mod_loaded-guarded
  NeoForge biome modifiers under mods/exile-wilderness/src/main/resources/data/exile_wilderness/
  .../{twilight,sift}/ so every Twilight Forest and Sift biome scores at least D=1 and F=1.
- `--from DIR`: overlays the 15 missing Twilight Forest air rows onto extracted TF biome originals
  into datapacks/exile-world/data/twilightforest/worldgen/biome/ (same contract as foreign_air.py).
- `--check`: verifies all generated feature/modifier files are up to date.

    python3 mods/exile-wilderness/tools/gen_tf_sift_biomes.py          # write feature files
    python3 mods/exile-wilderness/tools/gen_tf_sift_biomes.py --check  # verify up to date
    python3 mods/exile-wilderness/tools/gen_tf_sift_biomes.py --from build/tf-originals
"""
from __future__ import annotations

import argparse
import json
import pathlib
import sys

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from atmosphere import dust, plain  # noqa: E402
from biomegen import NS, ROOT, feature_conditions, i  # noqa: E402
from ringtable import LOCAL, VEGETAL, mix, one, span  # noqa: E402

REPO = HERE.parents[2]
OUT = REPO / "datapacks" / "exile-world"
UNDERGROUND = 7
STEPS = [
    "raw_generation", "lakes", "local_modifications", "underground_structures", "surface_structures",
    "strongholds", "underground_ores", "underground_decoration", "fluid_springs", "vegetal_decoration",
    "top_layer_modification",
]

# Air rows for the 15 Twilight Forest biomes that currently lack particles (#3407).
TWILIGHT_AIR: dict[str, dict] = {
    "twilightforest:lake": dust(0xD8ECE8, 0.5, 0.0015),                 # cool lake mist
    "twilightforest:stream": dust(0xD8ECE8, 0.4, 0.0012),               # stream spray
    "twilightforest:thornlands": plain("ash", 0.004),                   # bramble dust
    "twilightforest:final_plateau": plain("white_ash", 0.003),          # high-plateau chill ash
    "twilightforest:glacier": plain("snowflake", 0.007),                # glacier spindrift
    "twilightforest:underground": dust(0x6E6E72, 0.5, 0.002),           # deep cavern dust
    "twilightforest:dark_forest_center": plain("spore_blossom_air", 0.004),
    "twilightforest:dark_forest": plain("spore_blossom_air", 0.003),
    "twilightforest:highlands": dust(0xC8D8B0, 0.5, 0.002),             # highland mist
    "twilightforest:highlands_underground": plain("mycelium", 0.004),   # mushgloom spores
    "twilightforest:oak_savannah": dust(0xE6CF5A, 0.4, 0.0015),         # oak pollen
    "twilightforest:clearing": dust(0xF2E6A0, 0.4, 0.002),              # meadow pollen
    "twilightforest:snowy_forest": plain("snowflake", 0.005),           # falling snow
    "twilightforest:swamp": plain("spore_blossom_air", 0.003),          # fen spores
    "twilightforest:spooky_forest": plain("ash", 0.005),                # autumn dusk motes
}


def surface_files(subdir: str, name: str, rarity: int, biome: str, step: int,
                  mod: str, **config) -> dict[pathlib.Path, dict]:
    cfg = dict(config)
    for k in ("radius", "height", "rim"):
        if k in cfg:
            cfg[k] = span(cfg[k])
    fid = f"{subdir}/{name}"
    full_id = i(fid)
    base = ROOT / f"data/{NS}"
    return {
        base / f"worldgen/configured_feature/{fid}.json": {
            **feature_conditions(cfg, mod),"type": f"{NS}:landform", "config": cfg},
        base / f"worldgen/placed_feature/{fid}.json": {
            **feature_conditions(cfg, mod),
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
            "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": mod}],
            "type": "neoforge:add_features",
            "biomes": biome,
            "features": full_id,
            "step": STEPS[step],
        },
    }


def cave_files(subdir: str, name: str, rarity: int, biome: str, mod: str, **config) -> dict[pathlib.Path, dict]:
    cfg = dict(config)
    for k in ("radius", "height", "rim"):
        if k in cfg:
            cfg[k] = span(cfg[k])
    fid = f"{subdir}/{name}"
    full_id = i(fid)
    base = ROOT / f"data/{NS}"
    return {
        base / f"worldgen/configured_feature/{fid}.json": {
            **feature_conditions(cfg, mod),"type": f"{NS}:landform", "config": cfg},
        base / f"worldgen/placed_feature/{fid}.json": {
            **feature_conditions(cfg, mod),
            "feature": full_id,
            "placement": [
                {"type": "minecraft:rarity_filter", "chance": rarity},
                {"type": "minecraft:count", "count": 6},
                {"type": "minecraft:in_square"},
                {"type": "minecraft:height_range", "height": {
                    "type": "minecraft:uniform",
                    "min_inclusive": {"above_bottom": 8},
                    "max_inclusive": {"absolute": 48},
                }},
                {"type": "minecraft:environment_scan", "direction_of_search": "down", "max_steps": 12,
                 "target_condition": {"type": "minecraft:solid"},
                 "allowed_search_condition": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}},
                {"type": "minecraft:random_offset", "xz_spread": 0, "y_spread": 1},
                {"type": "minecraft:biome"},
            ],
        },
        base / f"neoforge/biome_modifier/{fid}.json": {
            "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": mod}],
            "type": "neoforge:add_features",
            "biomes": biome,
            "features": full_id,
            "step": STEPS[UNDERGROUND],
        },
    }


def build_files() -> dict[pathlib.Path, dict]:
    out: dict[pathlib.Path, dict] = {}
    tf = "twilightforest"
    sf = "the_sift"

    # ==================== TWILIGHT FOREST (Act 5) ====================
    # 1. D=0 biomes get 2 decorative set pieces each (+ functional deposit where F=0)
    tf_surface = [
        ("mere_mossy_drift", 8, f"{tf}:lake", VEGETAL, dict(
            shape="log", radius=(3, 5), height=1,
            body=mix(twilightforest__mangrove_log=3, twilightforest__twilight_oak_log=1),
            inner=one("moss_block"), inner_chance=0.2,
            dressing=one("moss_carpet"), dressing_chance=0.45,
        )),
        ("mere_cobble_shoals", 9, f"{tf}:lake", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=1,
            body=mix(mossy_cobblestone=3, clay=2),
            inner=one("gravel"), inner_chance=0.25,
        )),
        ("lake_clay_deposit", 10, f"{tf}:lake", LOCAL, dict(
            shape="bowl", radius=(3, 5), height=1,
            body=mix(clay=3, gravel=2),
            inner=one("twilightforest:liveroot_block"), inner_chance=0.25,
        )),

        ("stream_fallen_canopy", 8, f"{tf}:stream", VEGETAL, dict(
            shape="log", radius=(3, 5), height=1,
            body=mix(twilightforest__canopy_log=3, twilightforest__stripped_canopy_log=1),
            inner=one("moss_block"), inner_chance=0.2,
            dressing=one("moss_carpet"), dressing_chance=0.4,
        )),
        ("stream_gravel_bars", 9, f"{tf}:stream", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=1,
            body=mix(gravel=3, mossy_cobblestone=2),
            inner=one("clay"), inner_chance=0.2,
        )),
        ("stream_liveroot_vein", 10, f"{tf}:stream", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=1,
            body=mix(twilightforest__root=3, mossy_cobblestone=2),
            inner=one("twilightforest:liveroot_block"), inner_chance=0.3,
        )),

        ("thornlands_deadrock_spires", 8, f"{tf}:thornlands", LOCAL, dict(
            shape="column", radius=(2, 3), height=(4, 8),
            body=mix(twilightforest__deadrock=3, twilightforest__weathered_deadrock=2),
            inner=one("twilightforest:cracked_deadrock"), inner_chance=0.25,
        )),
        ("thornlands_bramble_arch", 16, f"{tf}:thornlands", LOCAL, dict(
            shape="arch", radius=(4, 6), height=(4, 7),
            body=mix(twilightforest__deadrock=3, twilightforest__cracked_deadrock=2),
            inner=one("twilightforest:weathered_deadrock"), inner_chance=0.2,
        )),
        ("thornlands_deadrock_ore", 10, f"{tf}:thornlands", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(twilightforest__deadrock=4, twilightforest__cracked_deadrock=1),
            inner=mix(raw_iron_block=2, coal_ore=2), inner_chance=0.22,
        )),

        ("final_plateau_monoliths", 9, f"{tf}:final_plateau", LOCAL, dict(
            shape="column", radius=(2, 3), height=(5, 9),
            body=mix(twilightforest__weathered_deadrock=3, twilightforest__deadrock=2),
            inner=one("twilightforest:cracked_deadrock"), inner_chance=0.25,
        )),
        ("final_plateau_cairns", 7, f"{tf}:final_plateau", VEGETAL, dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(twilightforest__weathered_deadrock=3, tuff=2),
            inner=one("twilightforest:deadrock"), inner_chance=0.15,
        )),
        ("final_plateau_carminite_vein", 11, f"{tf}:final_plateau", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(twilightforest__deadrock=4, twilightforest__cracked_deadrock=1),
            inner=one("twilightforest:carminite_block"), inner_chance=0.18,
        )),

        ("glacier_aurora_seracs", 9, f"{tf}:glacier", LOCAL, dict(
            shape="cone", radius=(3, 5), height=(4, 8),
            body=mix(packed_ice=3, blue_ice=1),
            inner=one("twilightforest:aurora_block"), inner_chance=0.2,
        )),
        ("glacier_ice_arches", 18, f"{tf}:glacier", LOCAL, dict(
            shape="arch", radius=(4, 6), height=(4, 7),
            body=mix(packed_ice=3, snow_block=2),
            inner=one("blue_ice"), inner_chance=0.2,
        )),

        # 2. Remaining F=0 Twilight Forest biomes each get 1 functional vein/deposit of their own
        ("dark_center_carminite_deposit", 10, f"{tf}:dark_forest_center", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(twilightforest__underbrick=3, twilightforest__cracked_underbrick=2),
            inner=one("twilightforest:carminite_block"), inner_chance=0.22,
        )),
        ("highlands_trollsteinn_vein", 9, f"{tf}:highlands", LOCAL, dict(
            shape="boulders", radius=(2, 4), height=(1, 3),
            body=mix(twilightforest__trollsteinn=3, mossy_cobblestone=2),
            inner={"type": "minecraft:simple_state_provider", "state": {"Name": "twilightforest:trollsteinn", "Properties": {f: "false" for f in ("north", "south", "east", "west", "up", "down")}}}, inner_chance=0.25,
        )),
        ("oak_savannah_ironwood_deposit", 10, f"{tf}:oak_savannah", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(twilightforest__root=3, coarse_dirt=2),
            inner=one("twilightforest:liveroot_block"), inner_chance=0.3,
        )),
        ("clearing_amber_deposit", 10, f"{tf}:clearing", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=1,
            body=mix(mossy_cobblestone=3, stone=2),
            inner=mix(raw_copper_block=2, amethyst_block=1), inner_chance=0.2,
        )),
        ("dense_forest_liveroot_vein", 9, f"{tf}:dense_forest", LOCAL, dict(
            shape="log", radius=(3, 5), height=1,
            body=mix(twilightforest__canopy_log=3, twilightforest__root=2),
            inner=one("twilightforest:liveroot_block"), inner_chance=0.28,
        )),
        ("dense_mushroom_mycelial_vein", 10, f"{tf}:dense_mushroom_forest", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(mycelium=3, mossy_cobblestone=2),
            inner=mix(twilightforest__liveroot_block=2, red_mushroom_block=1), inner_chance=0.25,
        )),
        ("firefly_forest_amber_vein", 10, f"{tf}:firefly_forest", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(mossy_cobblestone=3, twilightforest__twilight_oak_log=1),
            inner=mix(twilightforest__liveroot_block=2, glowstone=1), inner_chance=0.22,
        )),
        ("forest_mazestone_deposit", 10, f"{tf}:forest", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(twilightforest__mazestone=3, twilightforest__mossy_mazestone=2),
            inner=one("twilightforest:cracked_mazestone"), inner_chance=0.25,
        )),
        ("mushroom_forest_spore_deposit", 10, f"{tf}:mushroom_forest", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(mycelium=3, brown_mushroom_block=2),
            inner=one("twilightforest:liveroot_block"), inner_chance=0.25,
        )),
    ]
    for name, rarity, biome, step, cfg in tf_surface:
        out.update(surface_files("twilight", name, rarity, biome, step, tf, **cfg))

    # twilightforest:underground (D=0 -> 2 cave decorative set pieces)
    out.update(cave_files("twilight", "underground_root_flowstone", 5, f"{tf}:underground", tf,
                          shape="flowstone", radius=(3, 5), height=(5, 8),
                          body=mix(twilightforest__root=3, mossy_cobblestone=2),
                          inner=one("twilightforest:liveroot_block"), inner_chance=0.15))
    out.update(cave_files("twilight", "underground_moss_pillars", 6, f"{tf}:underground", tf,
                          shape="flowstone", radius=(2, 4), height=(4, 7),
                          body=mix(mossy_cobblestone=3, twilightforest__underbrick=1),
                          inner=one("moss_block"), inner_chance=0.2))

    # ==================== THE SIFT (Act 6) ====================
    # Cave biomes (3): siftslate_caves (D0 F0), overgrown_caves (D1 F0), soulshale_caves (D1 F0)
    out.update(cave_files("sift", "siftslate_caves_flowstone", 5, f"{sf}:siftslate_caves", sf,
                          shape="flowstone", radius=(3, 5), height=(5, 8),
                          body=mix(the_sift__siftslate=3, the_sift__cobbled_siftslate=2),
                          inner=one("the_sift:chiseled_siftslate"), inner_chance=0.1))
    out.update(cave_files("sift", "siftslate_caves_pillars", 6, f"{sf}:siftslate_caves", sf,
                          shape="flowstone", radius=(2, 4), height=(4, 7),
                          body=mix(the_sift__siftslate=3, the_sift__sonorous_deepslate=1),
                          inner=one("the_sift:cobbled_siftslate"), inner_chance=0.15))
    out.update(cave_files("sift", "siftslate_caves_siftite_vein", 6, f"{sf}:siftslate_caves", sf,
                          shape="flowstone", radius=(2, 4), height=(3, 5),
                          body=mix(the_sift__siftslate=4, the_sift__cobbled_siftslate=1),
                          inner=one("the_sift:siftslate_siftite_ore"), inner_chance=0.25))
    out.update(cave_files("sift", "overgrown_caves_charoite_vein", 6, f"{sf}:overgrown_caves", sf,
                          shape="flowstone", radius=(2, 4), height=(3, 5),
                          body=mix(the_sift__siftslate=3, the_sift__healthy_sculk=2),
                          inner=one("the_sift:siftslate_charoite_ore"), inner_chance=0.25))
    out.update(cave_files("sift", "soulshale_caves_siftite_ore", 6, f"{sf}:soulshale_caves", sf,
                          shape="flowstone", radius=(2, 4), height=(3, 5),
                          body=mix(the_sift__soulshale=4, the_sift__polished_soulshale=1),
                          inner=one("the_sift:soulshale_siftite_ore"), inner_chance=0.25))

    # Surface Sift biomes (8)
    sift_surface = [
        ("corrupted_sift_dark_vents", 8, f"{sf}:corrupted_sift", LOCAL, dict(
            shape="vents", radius=(4, 7), height=1,
            body=mix(the_sift__soulshale=3, the_sift__royal_sculk=2),
            inner=one("sculk"), inner_chance=0.25,
        )),
        ("corrupted_sift_shale_arch", 16, f"{sf}:corrupted_sift", LOCAL, dict(
            shape="arch", radius=(4, 7), height=(5, 8),
            body=mix(the_sift__soulshale=3, the_sift__soulshale_bricks=2),
            inner=one("the_sift:chiseled_soulshale"), inner_chance=0.15,
        )),
        ("coral_forest_charoite_deposit", 9, f"{sf}:coral_forest", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(the_sift__coral_soil=3, the_sift__siftslate=2),
            inner=one("the_sift:siftslate_charoite_ore"), inner_chance=0.24,
        )),
        ("coral_meadow_siftite_deposit", 9, f"{sf}:coral_meadow", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(the_sift__coral_soil=3, the_sift__cobbled_siftslate=2),
            inner=one("the_sift:siftslate_siftite_ore"), inner_chance=0.24,
        )),
        ("ichor_peaks_ichor_vein", 9, f"{sf}:ichor_snowy_peaks", LOCAL, dict(
            shape="column", radius=(2, 3), height=(3, 6),
            body=mix(the_sift__ichor_snow_block=3, the_sift__soulshale=2),
            inner=one("the_sift:soulshale_charoite_ore"), inner_chance=0.24,
        )),
        ("organic_desert_sculk_deposit", 9, f"{sf}:organic_desert", LOCAL, dict(
            shape="bowl", radius=(3, 5), height=(1, 2),
            body=mix(the_sift__dry_healthy_sculk=3, the_sift__siftslate=2),
            inner=mix(the_sift__royal_sculk=2, the_sift__siftslate_siftite_ore=2), inner_chance=0.26,
        )),
        ("overgrown_clearing_coal_vein", 9, f"{sf}:overgrown_clearing", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(the_sift__healthy_sculk=3, the_sift__siftslate=2),
            inner=one("the_sift:siftslate_coal_ore"), inner_chance=0.26,
        )),
        ("overgrown_forest_diamond_vein", 10, f"{sf}:overgrown_forest", LOCAL, dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(the_sift__siftslate=4, the_sift__healthy_sculk=1),
            inner=one("the_sift:siftslate_diamond_ore"), inner_chance=0.2,
        )),
        ("sift_wastes_soulshale_ore", 9, f"{sf}:sift_wastes", LOCAL, dict(
            shape="column", radius=(2, 3), height=(3, 5),
            body=mix(the_sift__soulshale=3, the_sift__cobbled_siftslate=2),
            inner=mix(the_sift__soulshale_siftite_ore=2, the_sift__soulshale_charoite_ore=2), inner_chance=0.25,
        )),
    ]
    for name, rarity, biome, step, cfg in sift_surface:
        out.update(surface_files("sift", name, rarity, biome, step, sf, **cfg))

    return out


def write_air(src: pathlib.Path, out: pathlib.Path, dry: bool) -> None:
    from foreign_air import apply  # noqa: E402
    done = missing = kept = 0
    for biome, air in TWILIGHT_AIR.items():
        ns, path = biome.split(":", 1)
        original = src / f"data/{ns}/worldgen/biome/{path}.json"
        if not original.exists():
            print("no original", biome)
            missing += 1
            continue
        data = json.loads(original.read_text())
        data["effects"], added = apply(data["effects"], air)
        if not added:
            kept += 1
            continue
        target = out / f"data/{ns}/worldgen/biome/{path}.json"
        if not dry:
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(json.dumps(data, indent=2) + "\n")
        done += 1
    print(f"{done} TF biomes given air, {kept} kept their own, {missing} without original")


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--check", action="store_true", help="verify generated feature/modifier files")
    ap.add_argument("--from", dest="src", type=pathlib.Path, help="extracted TF originals dir for air")
    ap.add_argument("--out", type=pathlib.Path, default=OUT)
    ap.add_argument("--dry-run", action="store_true")
    args = ap.parse_args()

    if args.src:
        write_air(args.src, args.out, args.dry_run)
        return 0

    files = build_files()
    stale = []
    for path, payload in sorted(files.items()):
        want = json.dumps(payload, indent=2) + "\n"
        if args.check:
            if not path.exists() or path.read_text() != want:
                stale.append(path)
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(want)
    if args.check:
        if stale:
            print(f"OUT OF DATE ({len(stale)} files): {stale[:5]}")
            return 1
        print(f"OK: {len(files)} Twilight Forest & Sift biome files up to date.")
        return 0
    print(f"Wrote {len(files)} files for Twilight Forest and The Sift biomes.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
