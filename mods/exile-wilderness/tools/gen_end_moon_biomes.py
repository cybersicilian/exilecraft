#!/usr/bin/env python3
"""Give the End (vanilla + Nullscape) and Moon (Rocketnautics) biomes distinct set pieces and
Act 8/9 resources of their own (#3405; docs/biome-audit.md).

Writes configured features, placed features, and mod_loaded-guarded NeoForge biome modifiers under
mods/exile-wilderness/src/main/resources/data/exile_wilderness/.../{end,moon}/ so every End and Moon
biome scores at least D=1 and F=1 without replacing any dimension biome JSONs.

    python3 mods/exile-wilderness/tools/gen_end_moon_biomes.py          # write files
    python3 mods/exile-wilderness/tools/gen_end_moon_biomes.py --check  # verify up to date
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


def landform_files(subdir: str, name: str, rarity: int, biome: str, step: int,
                   mods: list[str], **config) -> dict[pathlib.Path, dict]:
    cfg = dict(config)
    for k in ("radius", "height", "rim"):
        if k in cfg:
            cfg[k] = span(cfg[k])
    fid = f"{subdir}/{name}"
    full_id = i(fid)
    base = ROOT / f"data/{NS}"
    cond = ({"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": m} for m in mods]}
            if mods else {})
    return {
        base / f"worldgen/configured_feature/{fid}.json": {
            **feature_conditions(cfg, *mods),
            "type": f"{NS}:landform",
            "config": cfg,
        },
        base / f"worldgen/placed_feature/{fid}.json": {
            **feature_conditions(cfg, *mods),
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
            **cond,
            "type": "neoforge:add_features",
            "biomes": biome,
            "features": full_id,
            "step": STEPS[step],
        },
    }


def build_files() -> dict[pathlib.Path, dict]:
    # (subdir, name, rarity, biome, step, required_mods, landform_config)
    specs = [
        # ==================== END (Act 8 / Act 9 outer End) ====================
        ("end", "central_obsidian_ring", 10, "minecraft:the_end", LOCAL, [], dict(
            shape="ring", radius=(4, 6), height=1,
            body=mix(obsidian=3, crying_obsidian=1),
            inner=one("end_stone_bricks"), inner_chance=0.3,
        )),
        ("end", "central_end_cairns", 7, "minecraft:the_end", VEGETAL, [], dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(end_stone_bricks=3, obsidian=1),
            inner=one("crying_obsidian"), inner_chance=0.15,
        )),
        ("end", "central_ender_crystal_vein", 9, "minecraft:the_end", LOCAL, [], dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(obsidian=3, end_stone=2),
            inner=mix(crying_obsidian=2, amethyst_block=2), inner_chance=0.25,
        )),

        ("end", "barrens_ventifacts", 8, "minecraft:end_barrens", LOCAL, [], dict(
            shape="column", radius=(2, 3), height=(4, 8),
            body=mix(end_stone=4, purpur_block=1),
            inner=one("end_stone_bricks"), inner_chance=0.2,
        )),
        ("end", "barrens_fracture_bowl", 10, "minecraft:end_barrens", LOCAL, [], dict(
            shape="bowl", radius=(4, 7), height=(1, 2),
            body=mix(end_stone=3, cobbled_deepslate=1),
            inner=one("obsidian"), inner_chance=0.2,
        )),
        ("end", "barrens_enderite_vein", 11, "minecraft:end_barrens", LOCAL, [], dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(end_stone=4, obsidian=1),
            inner=one("exile_wilderness:enderite_ore"), inner_chance=0.22,
        )),

        ("end", "midlands_purpur_arch", 18, "minecraft:end_midlands", LOCAL, [], dict(
            shape="arch", radius=(4, 7), height=(5, 9),
            body=mix(purpur_block=2, end_stone_bricks=3),
            inner=one("purpur_pillar"), inner_chance=0.2,
        )),
        ("end", "midlands_chorus_mounds", 7, "minecraft:end_midlands", VEGETAL, [], dict(
            shape="boulders", radius=(2, 4), height=(1, 2),
            body=mix(end_stone=3, end_stone_bricks=1),
            inner=one("purpur_block"), inner_chance=0.15,
            dressing=one("purple_stained_glass"), dressing_chance=0.2,
        )),
        ("end", "midlands_enderite_ore", 10, "minecraft:end_midlands", LOCAL, [], dict(
            shape="bowl", radius=(3, 5), height=(1, 2),
            body=mix(end_stone=4, end_stone_bricks=1),
            inner=one("exile_wilderness:enderite_ore"), inner_chance=0.24,
        )),

        ("end", "small_islands_shatter_arch", 16, "minecraft:small_end_islands", LOCAL, [], dict(
            shape="arch", radius=(3, 5), height=(4, 7),
            body=mix(end_stone=3, end_stone_bricks=2),
            inner=one("obsidian"), inner_chance=0.15,
        )),
        ("end", "small_islands_star_deposit", 10, "minecraft:small_end_islands", LOCAL, [], dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(obsidian=2, end_stone=3),
            inner=mix(exile_wilderness__enderite_ore=2, raw_iron_block=1), inner_chance=0.22,
        )),

        ("end", "highlands_enderite_deposit", 10, "minecraft:end_highlands", LOCAL, [], dict(
            shape="column", radius=(2, 3), height=(3, 6),
            body=mix(end_stone_bricks=3, end_stone=2),
            inner=mix(exile_wilderness__enderite_ore=2, amethyst_block=1), inner_chance=0.22,
        )),

        ("end", "void_drifting_debris", 7, "nullscape:void_barrens", VEGETAL, ["nullscape"], dict(
            shape="boulders", radius=(2, 4), height=(1, 2),
            body=mix(blackstone=3, obsidian=2, end_stone_bricks=1),
            inner=one("crying_obsidian"), inner_chance=0.18,
        )),
        ("end", "void_shattered_arch", 18, "nullscape:void_barrens", LOCAL, ["nullscape"], dict(
            shape="arch", radius=(4, 7), height=(5, 9),
            body=mix(obsidian=3, blackstone=2),
            inner=one("crying_obsidian"), inner_chance=0.2,
        )),
        ("end", "void_obsidian_vein", 11, "nullscape:void_barrens", LOCAL, ["nullscape"], dict(
            shape="cone", radius=(3, 5), height=(3, 6),
            body=mix(obsidian=3, crying_obsidian=1),
            inner=one("exile_wilderness:enderite_ore"), inner_chance=0.2,
        )),

        ("end", "crystal_peaks_spires", 8, "nullscape:crystal_peaks", LOCAL, ["nullscape"], dict(
            shape="column", radius=(2, 3), height=(5, 10),
            body=mix(amethyst_block=3, calcite=2, tinted_glass=1),
            inner=one("amethyst_block"), inner_chance=0.3,
        )),
        ("end", "crystal_peaks_amethyst_geode", 9, "nullscape:crystal_peaks", LOCAL, ["nullscape"], dict(
            shape="boulders", radius=(2, 4), height=(2, 3),
            body=mix(calcite=3, smooth_basalt=2),
            inner=mix(amethyst_block=3, budding_amethyst=1), inner_chance=0.35,
        )),

        # ==================== MOON (Act 9, Rocketnautics) ====================
        ("moon", "maria_impact_glass", 8, "rocketnautics:lunar_maria", LOCAL, ["rocketnautics"], dict(
            shape="bowl", radius=(4, 7), height=(1, 2),
            body=mix(rocketnautics__lunar_regolith=3, rocketnautics__lunar_aged_basalt=1),
            inner=mix(tinted_glass=3, black_stained_glass=2), inner_chance=0.45,
        )),
        ("moon", "maria_basalt_ridges", 9, "rocketnautics:lunar_maria", LOCAL, ["rocketnautics"], dict(
            shape="hedge", radius=(3, 6), height=(1, 2),
            body=mix(rocketnautics__lunar_aged_basalt=3, smooth_basalt=2),
            inner=one("rocketnautics:lunar_shattered_regolith"), inner_chance=0.2,
        )),
        ("moon", "maria_titanium_deposit", 9, "rocketnautics:lunar_maria", LOCAL, ["rocketnautics"], dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(rocketnautics__lunar_aged_basalt=3, rocketnautics__lunar_regolith=2),
            inner=one("rocketnautics:titanium_ore"), inner_chance=0.25,
        )),

        ("moon", "highlands_old_lander", 22, "rocketnautics:lunar_highlands", LOCAL, ["rocketnautics"], dict(
            shape="cone", radius=(3, 4), height=(2, 3),
            body=mix(rocketnautics__lunar_regolith_brick=3, iron_block=2, copper_block=1),
            inner=mix(rocketnautics__booster_thruster=1, rocketnautics__titanium_casing=1, rocketnautics__raw_titanium_block=1),
            inner_chance=0.25,
        )),
        ("moon", "highlands_anorthosite_vein", 9, "rocketnautics:lunar_highlands", LOCAL, ["rocketnautics"], dict(
            shape="boulders", radius=(2, 4), height=(1, 2),
            body=mix(rocketnautics__lunar_rock_smooth=3, diorite=2),
            inner=mix(rocketnautics__titanium_ore=2, raw_iron_block=1), inner_chance=0.22,
        )),

        ("moon", "megaregolith_ejecta_ring", 10, "rocketnautics:lunar_megaregolith", LOCAL, ["rocketnautics"], dict(
            shape="ring", radius=(5, 8), height=1,
            body=mix(rocketnautics__lunar_shattered_regolith=3, rocketnautics__lunar_loose_regolith=2),
            inner=one("rocketnautics:lunar_fragmented_rock"), inner_chance=0.25,
        )),
        ("moon", "megaregolith_boulder_field", 6, "rocketnautics:lunar_megaregolith", VEGETAL, ["rocketnautics"], dict(
            shape="boulders", radius=(2, 4), height=(1, 3),
            body=mix(rocketnautics__lunar_fragmented_rock=3, rocketnautics__lunar_rock=2),
            inner=one("rocketnautics:lunar_shattered_regolith"), inner_chance=0.15,
        )),
        ("moon", "megaregolith_titanium_ore", 10, "rocketnautics:lunar_megaregolith", LOCAL, ["rocketnautics"], dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(rocketnautics__lunar_fragmented_rock=4, rocketnautics__lunar_regolith=1),
            inner=mix(rocketnautics__deepslate_titanium_ore=3, rocketnautics__raw_titanium_block=1),
            inner_chance=0.24,
        )),

        ("moon", "aged_chasm_terraces", 10, "rocketnautics:lunar_aged_chasm", LOCAL, ["rocketnautics"], dict(
            shape="terraces", radius=(5, 8), height=(2, 4),
            body=mix(rocketnautics__lunar_aged_basalt=3, rocketnautics__lunar_shattered_regolith=2),
            inner=one("rocketnautics:lunar_fragmented_rock"), inner_chance=0.2,
        )),
        ("moon", "aged_chasm_arches", 18, "rocketnautics:lunar_aged_chasm", LOCAL, ["rocketnautics"], dict(
            shape="arch", radius=(4, 7), height=(5, 8),
            body=mix(rocketnautics__lunar_aged_basalt=3, rocketnautics__lunar_fragmented_rock=2),
            inner=one("rocketnautics:lunar_rock"), inner_chance=0.15,
        )),
        ("moon", "aged_chasm_titanium_vein", 9, "rocketnautics:lunar_aged_chasm", LOCAL, ["rocketnautics"], dict(
            shape="column", radius=(2, 3), height=(3, 6),
            body=mix(rocketnautics__lunar_aged_basalt=4, rocketnautics__lunar_fragmented_rock=1),
            inner=mix(rocketnautics__deepslate_titanium_ore=2, raw_iron_block=1), inner_chance=0.22,
        )),

        ("moon", "basalt_chasm_vents", 9, "rocketnautics:lunar_basalt_chasm", LOCAL, ["rocketnautics"], dict(
            shape="vents", radius=(4, 7), height=1,
            body=mix(smooth_basalt=3, rocketnautics__lunar_aged_basalt=2),
            inner=one("obsidian"), inner_chance=0.2,
        )),
        ("moon", "basalt_chasm_columns", 8, "rocketnautics:lunar_basalt_chasm", LOCAL, ["rocketnautics"], dict(
            shape="column", radius=(2, 3), height=(4, 8),
            body=mix(basalt=3, rocketnautics__lunar_aged_basalt=2),
            inner=one("smooth_basalt"), inner_chance=0.2,
        )),
        ("moon", "basalt_chasm_iron_deposit", 9, "rocketnautics:lunar_basalt_chasm", LOCAL, ["rocketnautics"], dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(basalt=3, rocketnautics__lunar_aged_basalt=2),
            inner=mix(deepslate_iron_ore=2, rocketnautics__deepslate_titanium_ore=2), inner_chance=0.25,
        )),

        ("moon", "aged_spikes_talus", 6, "rocketnautics:lunar_aged_spikes", VEGETAL, ["rocketnautics"], dict(
            shape="boulders", radius=(2, 3), height=(1, 2),
            body=mix(rocketnautics__lunar_fragmented_rock=3, rocketnautics__lunar_rock_spiky=2),
            inner=one("rocketnautics:lunar_regolith"), inner_chance=0.15,
        )),
        ("moon", "aged_spikes_quartz_vein", 9, "rocketnautics:lunar_aged_spikes", LOCAL, ["rocketnautics"], dict(
            shape="column", radius=(2, 3), height=(3, 6),
            body=mix(rocketnautics__lunar_fragmented_rock=3, calcite=2),
            inner=mix(quartz_block=2, rocketnautics__titanium_ore=2), inner_chance=0.25,
        )),

        ("moon", "basalt_spikes_glass_cones", 9, "rocketnautics:lunar_basalt_spikes", LOCAL, ["rocketnautics"], dict(
            shape="cone", radius=(3, 5), height=(3, 6),
            body=mix(rocketnautics__lunar_aged_basalt=3, tinted_glass=1),
            inner=one("obsidian"), inner_chance=0.25,
        )),
        ("moon", "basalt_spikes_titanium_vein", 9, "rocketnautics:lunar_basalt_spikes", LOCAL, ["rocketnautics"], dict(
            shape="column", radius=(2, 3), height=(3, 6),
            body=mix(rocketnautics__lunar_aged_basalt=4, basalt=1),
            inner=mix(rocketnautics__deepslate_titanium_ore=2, raw_copper_block=1), inner_chance=0.24,
        )),
    ]
    out: dict[pathlib.Path, dict] = {}
    for subdir, name, rarity, biome, step, mods, cfg in specs:
        out.update(landform_files(subdir, name, rarity, biome, step, mods, **cfg))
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
        print(f"OK: {len(files)} End & Moon biome files up to date.")
        return 0
    print(f"Wrote {len(files)} files for End and Moon biomes.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
