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

from ringtable import VEGETAL, WATER, flowers, landform, mix, one, patches

BIOMES = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/data/exile_wilderness/worldgen/biome"

ERRATIC = dict(shape="boulders", radius=(2, 3), height=(1, 2), body=mix(granite=3, diorite=1), inner=one("cobblestone"),
               inner_chance=0.08, dressing=mix(short_grass=3, fern=1), dressing_chance=0.3)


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
        # The Welkin's islands: flower drifts on the bloom isle, peat pools on the fen, wind-scoured calcite on the gale isle.
        "bloom_isle": [(VEGETAL, flowers("bloom_drifts", patches(1610, "allium", "pink_tulip", "oxeye_daisy",
                                                                 "azure_bluet", "lilac", scale=0.02), 64, 4))],
        "sky_fen": [(VEGETAL, landform("sky_fen_pool", 2, shape="bowl", radius=(2, 4), height=(1, 2),
                                       body=one("moss_block"), inner=one("mud"), fluid=WATER,
                                       dressing=mix(short_grass=3, fern=1), dressing_chance=0.4))],
        "gale_isle": [(VEGETAL, landform("gale_calcite", 3, shape="boulders", radius=(1, 3), height=(1, 3),
                                         body=one("calcite"), inner=one("diorite"), inner_chance=0.1))],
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
