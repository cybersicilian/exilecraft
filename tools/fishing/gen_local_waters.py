#!/usr/bin/env python3
"""Local waters: places smaller than a biome with a catch of their own (#789), on the Tide engine.

A local water is a microbiome's water (Exile Wilderness, docs/biomes.md "Microbiomes"), told apart by what lies round
the hook (Tide's block_nearby condition on a block tag) and its height. Each of its fish is a Tide *merger* entry
("parent" is the fish itself): it adds a bite with the water's conditions and its own weight, takes the fish's size,
speed and minigame from Tide's file, and adds no journal entry, while the fish's own entry still decides everything
else about it. Exile Core's Fishing gates still apply (a crystalline carp is a deep-water fish at Fishing 30).

Writes mods/exile-wilderness/src/main/resources/data/exile_wilderness/fishing/fish/<water>/<fish>.json and the tag
exile_wilderness:fishing/<water> for each water's bed. Run from anywhere: python3 tools/fishing/gen_local_waters.py
"""
import json
import pathlib
import shutil
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
TIDE_FISH = ROOT / "mods/tide/src/generated-1.21.1/resources/data/tide/fishing/fish"
OUT = ROOT / "mods/exile-wilderness/src/main/resources/data/exile_wilderness"

# water: (bed blocks, radius searched round the hook, lowest y, {fish: selection weight})
WATERS = {
    # A crater lake (Frontier outward, mountains and highlands): clear, deep, cold water in a tuff bowl. Trout as in a
    # stocked mountain lake, now and then a sturgeon from the depths, and its signature, the crystalline carp, which
    # elsewhere lives only in deep caves below y 10.
    "crater_lake": (["minecraft:tuff"], 12, 63, {
        "tide:rainbow_trout": 30, "tide:brook_trout": 20, "tide:crystalline_carp": 12, "tide:sturgeon": 5}),
    # A Sinkwater Karst sinkhole (#1659): a limestone shaft down to the flooded caves, the one place cave fish come up
    # within reach of the surface. Devil's Hole pupfish live in just such a limestone cavern pool.
    "karst_sinkhole": ([{"id": "create:limestone", "required": False}], 8, 20, {
        "tide:devils_hole_pupfish": 20, "tide:cave_eel": 20, "tide:glowfish": 15, "tide:cave_crawler": 15,
        "tide:dripstone_darter": 10}),
}
KEEP = ("fish", "bucket", "strength", "speed", "behavior", "size", "display_data", "selection_quality")


def tide_file(fish):
    hits = list(TIDE_FISH.glob(f"*/{fish.split(':')[1]}.json"))
    if len(hits) != 1:
        sys.exit(f"{fish}: expected one Tide fish file, found {hits}")
    return json.loads(hits[0].read_text())


def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n")


def main():
    shutil.rmtree(OUT / "fishing/fish", ignore_errors=True)
    for water, (bed, radius, low, fish) in WATERS.items():
        write(OUT / f"tags/block/fishing/{water}.json", {"values": bed})
        where = [{"type": "tide:fluid", "fluid": "water"}, {"type": "tide:freshwater"},
                 {"type": "tide:dimension", "dimensions": ["minecraft:overworld"]},
                 {"type": "tide:above", "y": low},
                 {"type": "tide:block_nearby", "blocks": f"exile_wilderness:fishing/{water}", "radius": radius}]
        for f, weight in fish.items():
            src = tide_file(f)
            entry = {k: src[k] for k in KEEP if k in src}
            entry.update({"parent": f, "show_in_journal": False, "conditions": where, "selection_weight": weight})
            write(OUT / f"fishing/fish/{water}/{f.split(':')[1]}.json", entry)
    print(f"local waters: {len(WATERS)}, {sum(len(w[3]) for w in WATERS.values())} fish entries")


if __name__ == "__main__":
    main()
