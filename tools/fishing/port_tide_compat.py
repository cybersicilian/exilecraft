#!/usr/bin/env python3
"""Ports Tide Extra Compatibility's fish for the mods we ship into Exile Core's data, on the Tide engine.

Tide Extra Compatibility (Silent Autopsy, MIT; modrinth.com/datapack/tide-extra-compatibility) makes other mods' fish
catchable with Tide for about 30 mods. The pack ships ten of them, so we keep our own copies of only those files and
fit them to the pack instead of shipping its jar (Ian, 2026-12-09):
  - files for mods we don't ship are left out, as are fish the pack has hidden or deduped (SKIP gives each reason);
  - EDITS fits a file to our waters: Exile Frontier's regions for fresh fish, real seas for sea fish, dead buckets out;
  - MOVE puts a fish in another of Tide's folders, which Exile Core's Fishing gates read (gen_fishing_data.py).
Each file keeps its upstream id (data/<mod>/fishing/fish/<folder>/<name>.json) and `associated_mods`, so it loads only
with its mod. The MIT notice ships in Exile Core's jar (NOTICE); LIST records what was written. After a new release of the pack, download its jar and
run, from anywhere: python3 tools/fishing/port_tide_compat.py <tide-extra-compatibility-X.jar>
then python3 tools/fishing/gen_fishing_data.py (Exile Core's water tags and legal lengths read these files).
"""
import json
import pathlib
import sys
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[2]
OUT = ROOT / "mods/exile-core/src/main/resources/data"
# Outside data/, where no loader reads: the notice ships in the jar, the list stays in the repository.
NOTICE = ROOT / "mods/exile-core/src/main/resources/META-INF/licenses/tide-extra-compatibility.txt"
LIST = ROOT / "tools/fishing/tide_compat_ported.json"
SOURCE = "Ported from Tide Extra Compatibility 2.3.0 (Silent Autopsy, MIT); tools/fishing/port_tide_compat.py"

# Mods the pack ships that the compat pack covers (pack/mods/*.pw.toml).
MODS = {"alexscaves", "alexsmobs", "aquamirae", "crabbersdelight", "crittersandcompanions", "culturaldelights",
        "miners_delight", "naturalist", "spawn", "undergarden"}

SKIP = {
    # Both squid mods' raw squid are hidden in the pack (and Miner's Delight's files name its 1.20 id, miners_delight).
    "culturaldelights/fishing/fish/saltwater/squid.json": "squid hidden in the pack",
    "culturaldelights/fishing/fish/underground/glow_squid.json": "glow squid hidden in the pack",
    "miners_delight/fishing/fish/saltwater/squid.json": "squid hidden in the pack",
    "miners_delight/fishing/fish/underground/glow_squid.json": "glow squid hidden in the pack",
    "naturalist/fishing/fish/freshwater/catfish.json": "Naturalist's catfish is cut for Tide's catfish (fauna dedupe)",
    "naturalist/fishing/fish/freshwater/bass.json": "Tide's largemouth and smallmouth bass are the catch; one bass",
    "crittersandcompanions/fishing/fish/freshwater/clam.json": "a stub that only hides the clam from the journal (off)",
    "crabbersdelight/fishing/fish/saltwater/crab.json": "Crabber's Delight's crab item is hidden in the pack",
}

FRESH = ["#minecraft:is_river", "#exile_frontier:fishing/temperate", "#exile_frontier:fishing/warm",
         "#exile_frontier:fishing/wet"]
WARM_SEAS = ["minecraft:ocean", "minecraft:lukewarm_ocean", "minecraft:warm_ocean", "minecraft:deep_lukewarm_ocean",
             "exile_wilderness:barrier_reef"]


def found_in(biomes):
    def edit(data):
        data["conditions"] = [c for c in data["conditions"] if c["type"] != "tide:found_in"]
        data["conditions"].append({"type": "tide:found_in", "biomes": biomes})
    return edit


def fathom_trench(data):
    # The native Abyssal Chasm route remains; the exact Fathom biome is its second, deep-line route (#3686).
    exact = {"type": "tide:exact_biome", "biomes": ["exile_wilderness:hadal_trench"]}
    data["conditions"] = [c if c["type"] == "tide:fluid" else {"type": "tide:either", "a": c, "b": exact}
                          for c in data["conditions"]]
    data["conditions"].append({"type": "tide:either",
                               "a": {"type": "tide:dimension", "dimensions": ["minecraft:overworld"]},
                               "b": {"type": "tide:dimension", "dimensions": ["exile_wilderness:fathom"]}})


def drop_bucket(data):
    data.pop("bucket", None)  # a bucket the pack has no item for (the item id would fail the whole file)


EDITS = {
    "alexscaves/fishing/fish/saltwater/tripodfish.json": fathom_trench,
    # Koi live in ponds and slow rivers: our streams and lakes lie in land biomes, so the warm and temperate regions too.
    "crittersandcompanions/fishing/fish/freshwater/koi_fish.json": found_in(FRESH),
    "crittersandcompanions/fishing/loot/clam_treasure.json": found_in(FRESH),
    # Flying fish are tropical: warm seas and the barrier reef, not only the plain ocean.
    "alexsmobs/fishing/fish/saltwater/flying_fish.json": found_in(WARM_SEAS),
    # Bluefish also in the Boundary Seas, the pack's own sea round the land.
    "spawn/fishing/fish/saltwater/bluefish.json": found_in(["minecraft:ocean", "minecraft:cold_ocean",
                                                            "exile_wilderness:boundary_sea"]),
    # Aquamirae 7.2.13 has no spinefish bucket.
    "aquamirae/fishing/fish/saltwater/spinefish.json": drop_bucket,
}

# The Undergarden is a cave layer below the overworld: its gwibling is a cave fish for the Fishing gates (Fishing 10).
MOVE = {"undergarden/fishing/fish/freshwater/gwibling.json": "undergarden/fishing/fish/underground/gwibling.json"}

# The compat pack ships its loot tables at the 1.20 path (loot_tables/); 1.21.1 reads loot_table/.
LOOT_PATHS = ("loot_tables/", "loot_table/")

MIT = """Tide Extra Compatibility (https://modrinth.com/datapack/tide-extra-compatibility), by Silent Autopsy.
Licensed under the MIT License. The fish and loot files under data/<mod>/fishing/ and data/<mod>/loot_table/ listed in
tools/fishing/tide_compat_ported.json are copied from version 2.3.0 and changed for Exilecraft (tools/fishing/port_tide_compat.py).

MIT License

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated
documentation files (the "Software"), to deal in the Software without restriction, including without limitation the
rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit
persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the
Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE
WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR
COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR
OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
"""


def wanted(name):
    parts = name.split("/")
    return (len(parts) > 3 and parts[0] == "data" and parts[1] in MODS and name.endswith(".json")
            and (parts[2] == "fishing" or parts[2] in ("loot_tables", "loot_table")))


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    previous = json.loads(LIST.read_text()) if LIST.exists() else []
    for rel in previous:
        (OUT / rel).unlink(missing_ok=True)
    ported, skipped = [], []
    with zipfile.ZipFile(sys.argv[1]) as jar:
        for name in sorted(jar.namelist()):
            if not wanted(name):
                continue
            rel = name[len("data/"):]
            if rel in SKIP:
                skipped.append(rel)
                continue
            data = json.loads(jar.read(name))
            if rel.split("/")[1] == "fishing":
                EDITS.get(rel, lambda d: None)(data)
                data = {"_comment": SOURCE, **data}
            dest = MOVE.get(rel, rel).replace(*LOOT_PATHS)
            path = OUT / dest
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(json.dumps(data, indent=2) + "\n")
            ported.append(dest)
    missing = [p for p in list(SKIP) + list(EDITS) + list(MOVE) if p not in skipped and
               MOVE.get(p, p).replace(*LOOT_PATHS) not in ported]
    if missing:
        sys.exit(f"named here but not in the jar (renamed upstream?): {missing}")
    NOTICE.parent.mkdir(parents=True, exist_ok=True)
    NOTICE.write_text(MIT)
    LIST.write_text(json.dumps(ported, indent=2) + "\n")
    print(f"tide compat: {len(ported)} files ported, {len(skipped)} skipped")


if __name__ == "__main__":
    main()
