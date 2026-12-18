#!/usr/bin/env python3
"""Air for the other mods' biomes: BloomingNature, Autumnity, Spawn, the Aether and three singles (ambience pass,
2026-12-17; Ian: "I want every biome to feel ambient and alive").

atmosphere.py holds the air of our own biomes and foreign_air.py that of Terralith's and vanilla's. The survey
(tools/worldgen/biome_content/ambience.py) found the rest of the overworld's airless land here: every BloomingNature
biome, Autumnity's two, Spawn's islands and ant gardens, and the Aether's four. Same rules as the other two tables: one
particle per biome, what its own ground or trees would give off, 0.001-0.003; rivers and open sea keep none; a biome
whose original already has a particle keeps it.

A biome's air can only be set by replacing its whole file (see foreign_air.py), so each row is written as the mod's own
biome file plus that one key, into datapacks/exile-world. The originals are read straight out of the mod jars:

    python3 mod_air.py --mods pack-run/server/mods [--dry-run]

The copies pin the mod versions they were read from (PINNED below is what was read on 2026-12-17). After one of these
mods is updated, run this again, or our copy hides whatever its biome gained.
"""
from __future__ import annotations

import argparse
import json
import pathlib
import sys
import zipfile

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from atmosphere import dust, plain  # noqa: E402
from foreign_air import OUT, apply  # noqa: E402

B = "bloomingnature:"
S = "spawn:"
A = "aether:"
POLLEN = dust(0xE8E0A0, 0.4, 0.0015)
SEED = dust(0xE8E0B8, 0.4, 0.0015)       # dry grass seed
FLUFF = dust(0xF4F1E6, 0.5, 0.0015)      # seed-fluff off wet ground
SPRAY = dust(0xE6F0F2, 0.5, 0.0015)      # sea spray

#: The jars the copies were made from.
PINNED = {"bloomingnature": "letsdo-bloomingnature-neoforge-1.1.13", "autumnity": "autumnity-1.21.1-6.0.1",
          "spawn": "spawn-4.0.8-1.21.1", "aether": "aether-1.21.1-1.5.10-neoforge",
          "ars_nouveau": "ars_nouveau (the pack's 1.21.1 build)", "goety": "goety (the pack's 1.21.1 build)",
          "fishofthieves": "fish_of_thieves-mc1.21.1-v21.1.3.1-neoforge",
          "minecraft (the End), nullscape": "Nullscape_1.21.x_v1.2.14"}

AIR: dict[str, dict] = {
    # ---- BloomingNature -----------------------------------------------------------------------------------------
    B + "aspen_forest": dust(0xE8C84A, 0.5, 0.002),       # aspen leaves turning, a fleck at a time
    B + "golden_glade": dust(0xF0C040, 0.5, 0.003),       # the glade's gold coming down
    B + "larch_forest": dust(0xD8B040, 0.4, 0.002),       # larch needles
    B + "highland_woods": dust(0xE6CF5A, 0.4, 0.0015),    # conifer pollen
    B + "forest_edge": dust(0xE8E0A0, 0.4, 0.001),        # motes where the light gets in
    B + "flower_glade": dust(0xF2E6A0, 0.4, 0.002),       # pollen over the flowers
    B + "cypress_fields": dust(0xE6CF5A, 0.4, 0.0015),    # cypress pollen
    B + "cold_grassland": dust(0xE8E0B8, 0.5, 0.002),     # seed on a steady wind
    B + "brushland": SEED,
    B + "baobab_savanna": dust(0xB0704A, 0.5, 0.002),     # red earth
    B + "desert_oasis": POLLEN,                           # palm pollen by the water
    B + "fen": dust(0xFAFAF2, 0.6, 0.002),                # bog cotton
    B + "marshland": FLUFF,
    # ---- Autumnity ----------------------------------------------------------------------------------------------
    "autumnity:maple_forest": dust(0xD86A28, 0.6, 0.002),  # maple flecks between the trees' own falling leaves
    "autumnity:pumpkin_fields": dust(0xE9D58A, 0.5, 0.002),  # chaff
    # ---- Spawn's islands and ant gardens ------------------------------------------------------------------------
    S + "ant_gardens": plain("spore_blossom_air", 0.002),
    S + "dodo_island": POLLEN,
    S + "tropical_island": POLLEN,
    S + "sandy_island": dust(0xD8C9A0, 0.5, 0.002),       # sand
    S + "rocky_shore": SPRAY,
    S + "tide_pool": SPRAY,
    "fishofthieves:tropical_island": POLLEN,
    # ---- The Aether: four densities of one wood, told apart in the air too --------------------------------------
    A + "skyroot_meadow": dust(0xFFF4C0, 0.4, 0.0015),    # golden pollen
    A + "skyroot_grove": dust(0xFFFFFF, 1.2, 0.002),      # cloud wisps through the thin trees
    A + "skyroot_woodland": dust(0xF0D890, 0.4, 0.002),   # golden-oak motes
    A + "skyroot_forest": dust(0xDDE3E6, 1.2, 0.003),     # cloud caught under the canopy
    # ---- The End (Ian, 2026-12-17: "the End should get drifting dust"): Nullscape's files for the vanilla ids ---
    "minecraft:the_end": dust(0xC8BEDC, 0.5, 0.001),          # pale end-stone dust round the dragon's island
    "minecraft:end_highlands": dust(0xB79AD0, 0.5, 0.0015),   # chorus-violet motes
    "minecraft:end_midlands": dust(0xC8BEDC, 0.5, 0.0015),
    "minecraft:end_barrens": dust(0xD6D2B4, 0.5, 0.0015),     # bare end stone, yellower
    "minecraft:small_end_islands": dust(0xC8BEDC, 0.4, 0.001),
    "nullscape:void_barrens": dust(0x8E86A8, 0.5, 0.001),     # dimmer, out by the void
    # ---- Singles ------------------------------------------------------------------------------------------------
    "ars_nouveau:archwood_forest": dust(0xB48CE0, 0.4, 0.0015),  # source-coloured motes under the archwoods
    "goety:windswept_peaks": dust(0x9A9A9A, 0.5, 0.0015),        # stone dust
}


def originals(mods: pathlib.Path) -> dict[str, dict]:
    """biome id -> its file, from the first jar that holds it, for the rows in AIR only."""
    want = {f"data/{b.split(':')[0]}/worldgen/biome/{b.split(':')[1]}.json": b for b in AIR}
    found: dict[str, dict] = {}
    for jar in sorted(mods.glob("*.jar")):
        try:
            z = zipfile.ZipFile(jar)
        except zipfile.BadZipFile:
            continue
        for name in set(z.namelist()) & set(want):
            found.setdefault(want[name], json.loads(z.read(name)))
    return found


def write(mods: pathlib.Path, out: pathlib.Path, dry: bool) -> None:
    have = originals(mods)
    done = kept = 0
    for biome, air in AIR.items():
        data = have.get(biome)
        if data is None:
            print("no original", biome)
            continue
        if "effects" not in data or "features" not in data:
            sys.exit(f"{biome} is not a whole biome file; refusing to write a partial override")
        data["effects"], added = apply(data["effects"], air)
        if not added:
            print("has its own air", biome)
            kept += 1
            continue
        ns, path = biome.split(":", 1)
        target = out / f"data/{ns}/worldgen/biome/{path}.json"
        if not dry:
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(json.dumps(data, indent=2) + "\n")
        done += 1
    print(f"{done} biomes given air{' (dry run)' if dry else ''}, {kept} kept their own, {len(AIR) - len(have)} without an original")


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--mods", type=pathlib.Path, help="a pack's mods folder, to read the original biome files from")
    ap.add_argument("--out", type=pathlib.Path, default=OUT, help="the data pack to write overrides into")
    ap.add_argument("--dry-run", action="store_true")
    a = ap.parse_args()
    if not a.mods:
        ap.print_help()
        return
    write(a.mods, a.out, a.dry_run)


if __name__ == "__main__":
    main()
