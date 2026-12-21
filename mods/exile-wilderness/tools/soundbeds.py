#!/usr/bin/env python3
"""The sound bed of each biome AmbientSounds does not know by name (ambience pass, 2026-12-17; Ian: "I want every
biome to feel ambient and alive").

AmbientSounds (the pack's one ambient engine, docs/systems/music.md) plays birds wherever trees stand and crickets
wherever grass does, whatever the biome. The beds with a character of their own (frogs and doves in a swamp, surf and
gulls on a beach, the mesa's wind, a desert's cicadas, the open plain's night) are chosen by the biome's id: a region
lists words, and a biome whose id holds one of them gets that bed. Ours are named for English country ("sedgemere",
"chalk_downs", "hay_meads"), so most held no such word and had only the generic bed, and two held one by accident:
"hazel_coppice" and "wild_rice_mere" both hold "ice", which gave the spawn wood and a warm mere the arctic wind.

BEDS names each such biome to the region whose bed fits it; QUIET takes a biome out of a region that claimed it by
accident. The engine stacks region files across resource packs: a file with `"stack": "add"` appends its lists to the
region of the same name and leaves the rest of it alone (AmbientStackType.add, read from AmbientSounds 6.3.11), so
nothing of AmbientSounds' is copied or pinned here. The mod loads after ambientsounds (neoforge.mods.toml) so its
files come later in the stack; were the order ever the other way round, theirs would simply replace ours and the beds
would be as before.

    python3 soundbeds.py     # writes assets/ambientsounds/basic/regions/*.json

Only regions with no number of their own at the top (volume, pitch, mute) are stacked onto: an added file sets those
back to their defaults. Regions that choose by trees or grass alone (forest, grass) need no names. Biomes whose
silence is their character (the Reaches, the Quiet, the Core, HBM's crater) are left out on purpose.
"""
from __future__ import annotations

import json
import pathlib
import shutil

OUT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/ambientsounds/basic/regions"
W = "exile_wilderness:"
T = "terralith:"
S = "spawn:"

#: region -> the biomes it gains. Each biome is named whole, so no other biome is caught by the word.
BEDS: dict[str, list[str]] = {
    # Frogs by day and more by night, swamp crickets, a mourning dove where there are trees (warm wet ground only:
    # the region itself keeps to 0.5 and warmer, so the cold fens stay quiet).
    "swamp": [W + "sedgemere", W + "wild_rice_mere"],
    # The open country's crickets by day and night and cicadas after dark.
    "plains": [W + "chalk_downs", W + "hay_meads", W + "hedgerow_country", W + "loess_bluffs", W + "gorse_common",
               W + "bloom_isle", T + "blooming_plateau", T + "alpha_islands"],
    # Heavy wind, and wind in the leaves where trees stand: the open cold ground and the islands above the clouds.
    # The Malign Isle keeps the high wind and nothing else: no birdsong plays over the malignance's ground.
    "highland": [W + "outwash_plain", W + "gale_isle", W + "sky_isle", W + "welkin", W + "malign_isle"],
    # The mesa's dry wind over bare ground: the salt pan and the giants' bone field.
    "mesa": [W + "saltcrust_flats", W + "titans_rest"],
    # Wind and the desert's cicadas over the dunes.
    "desert": [W + "stormglass_erg"],
    # The deep ocean bed (including underwater whale calls) follows all three Fathom zones.
    # They deliberately do not carry is_ocean: that tag would also invite overworld structures.
    "ocean": [W + "fathom", W + "abyssal_plain", W + "hadal_trench"],
    # Surf and gulls on the small islands' shores.
    "beach": [S + "sandy_island", S + "dodo_island", S + "tide_pool", S + "volcanic_island"],
    # The jungle's insects and birds in the ant gardens.
    "jungle": [S + "ant_gardens"],
}

#: region -> the biomes it must not claim. Both hold "ice" in their names; neither is cold.
QUIET: dict[str, list[str]] = {
    "cold": [W + "hazel_coppice", W + "wild_rice_mere"],
    "cold.artic": [W + "hazel_coppice", W + "wild_rice_mere"],
}

#: Regions whose biome words sit inside a variant, not at the top: a name is added as one more variant.
BY_VARIANT = {"cold": [T + "glacial_chasm", T + "skylands_winter"]}


def files() -> dict[str, dict]:
    out: dict[str, dict] = {}
    for region in sorted(set(BEDS) | set(QUIET) | set(BY_VARIANT)):
        row: dict = {"stack": "add"}
        if region in BEDS:
            row["biomes"] = BEDS[region]
        if region in QUIET:
            row["bad-biomes"] = QUIET[region]
        if region in BY_VARIANT:
            row["variants"] = [{"biomes": BY_VARIANT[region]}]
        out[region] = row
    return out


def main() -> None:
    shutil.rmtree(OUT, ignore_errors=True)
    OUT.mkdir(parents=True)
    table = files()
    for region, row in table.items():
        (OUT / f"{region}.json").write_text(json.dumps(row, indent=2) + "\n")
    print(len(table), "regions stacked;", sum(len(v) for v in BEDS.values()) + sum(len(v) for v in BY_VARIANT.values()),
          "beds named,", len({b for v in QUIET.values() for b in v}), "biomes taken out of a wrong one")


if __name__ == "__main__":
    main()
