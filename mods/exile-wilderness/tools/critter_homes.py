#!/usr/bin/env python3
"""More homes for the wild creatures: the biomes the broad tags miss (ambience pass, 2026-12-17; Ian: "I want every
biome to feel ambient and alive").

gen_wild_creatures.py gives each bird, insect and amphibian a home by vanilla's kinds of biome (forest, taiga, plains,
savanna, jungle, river, swamp). A biome in none of those kinds had none of them, and so no dawn chorus and no insect
chorus either, since both read the same home tag (entity/WildChorus). The survey (tools/worldgen/biome_content/
ambience.py) found about forty of our own biomes and some eighty of Terralith's, vanilla's and Spawn's like that. Most are meant to
be sparse (peaks, deserts, badlands, open sea, volcanic ground) and stay so. EXTRA names the ones where small life
belongs, each creature only where it would really live:

- the moor and the high scrub get the open-ground birds and insects
- the warm pools in the cold (Smokewater Hollows) get the amphibians and a kingfisher: the one place in the Hardlands
  that croaks
- the hot dry woods and scarps get cicadas, the oases cicadas and tree frogs
- the salt marsh and tidal flats get their herons
- Terralith's valleys, clearings, shrublands and sky islands, which are woods and grass in all but tag, get what
  woods and grass get

gen_wild_creatures.py adds these to the home tags it writes, and a creature's bestiary page keeps the broad habitat
only. Weights and group sizes are the creature's own, unchanged; each still obeys its own placement rule (a kingfisher
or heron only stands where the fishing is good).

    python3 critter_homes.py     # rewrites tags/worldgen/biome/spawns/<creature>.json for the creatures below
"""
from __future__ import annotations

import json
import pathlib

RES = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources"
NS = "exile_wilderness"
W = NS + ":"
T = "terralith:"
M = "minecraft:"

SHRUB = [T + "shrubland", T + "hot_shrubland", T + "rocky_shrubland"]
CLEARINGS = [T + "lush_valley", T + "valley_clearing", T + "shield_clearing"]
SKYLANDS = [T + "skylands_spring", T + "skylands_summer", T + "skylands_autumn"]
OASES = [T + "desert_oasis", T + "red_oasis", "bloomingnature:desert_oasis"]
WINDSWEPT = [M + "windswept_forest", M + "windswept_hills"]

EXTRA: dict[str, list[str]] = {
    "finch": [W + "heathmoor", W + "krummholz", T + "alpha_islands", T + "caldera", *CLEARINGS, *SKYLANDS, *WINDSWEPT],
    "wren": [W + "krummholz", T + "yosemite_cliffs", T + "skylands_autumn", M + "windswept_forest", *CLEARINGS[:2]],
    "thrush": [T + "skylands_spring", *CLEARINGS],
    "woodpecker": [T + "yellowstone", T + "yosemite_cliffs", T + "valley_clearing", T + "shield_clearing", M + "windswept_forest"],
    "quail": [W + "heathmoor", T + "cold_shrubland", T + "blooming_plateau", T + "alpha_islands", *SHRUB],
    "cricket": [W + "heathmoor", W + "salt_marsh", T + "blooming_plateau", T + "alpha_islands", "spawn:ant_gardens",
                *SHRUB, *CLEARINGS[1:]],
    "grasshopper": [W + "heathmoor", W + "alpine_tundra", T + "blooming_plateau", *SHRUB[:2]],
    "cicada": [W + "banded_scarps", W + "cactus_forest", T + "lush_desert", M + "wooded_badlands",
               T + "skylands_summer", "spawn:ant_gardens", "spawn:tropical_island", *SHRUB[:2], *OASES],
    "mantis": [W + "cactus_forest", T + "lush_desert", "spawn:ant_gardens", "spawn:tropical_island", *SHRUB[:2],
               *OASES],
    "tree_frog": [W + "smokewater_hollows", "spawn:ant_gardens", "spawn:tropical_island", *OASES],
    "newt": [W + "smokewater_hollows", T + "lush_valley"],
    "fire_salamander": [T + "lush_valley", T + "yellowstone"],
    "kingfisher": [W + "smokewater_hollows", W + "salt_marsh", *OASES],
    "heron": [W + "salt_marsh", W + "tidal_flats"],
}


def optional(ids):
    return [{"id": i, "required": False} for i in ids]


def main() -> None:
    from gen_wild_creatures import CREATURES
    for creature, more in EXTRA.items():
        home = CREATURES[creature][4]
        path = RES / f"data/{NS}/tags/worldgen/biome/spawns/{creature}.json"
        path.write_text(json.dumps({"replace": False, "values": optional(home + more)}, indent=2, ensure_ascii=False) + "\n")
    print(sum(len(v) for v in EXTRA.values()), "homes added for", len(EXTRA), "creatures")


if __name__ == "__main__":
    main()
