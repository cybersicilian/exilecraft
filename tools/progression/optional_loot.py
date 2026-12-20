#!/usr/bin/env python3
"""Rebuild #3638 block drops from the pinned mod jars. Pass the staged mods directory, optionally --check."""
import argparse
import json
from pathlib import Path
from zipfile import ZipFile

DATA = Path(__file__).resolve().parents[2] / "datapacks/exile-progression/data"
DYES = set("amber aqua beige coral forest ginger indigo maroon mint navy olive rose slate tan teal verdant".split())
POSTS = {prefix + wood + "_post" for prefix in ("", "stripped_")
         for wood in "acacia bamboo birch cherry crimson dark_oak jungle mangrove spruce warped".split()}
TRACKS = tuple("track_" + mod + "_" for mod in "biomesoplenty blue_skies byg create_dd hexcasting natures_spirit tfc".split())
# Select only optional self-drops. Preserve the upstream roll, explosion conditions and random sequence.
RULES = (
    ("Design-n-Decor-*", "dndecor", 256, lambda b: b.removeprefix("solid_").split("_")[0] in DYES),
    ("railways-*", "railways", 243, lambda b: b.startswith(TRACKS)),
    ("Quark-*", "quark", 20, lambda b: b in POSTS),
    ("Create?Encased-*", "createcasing", 9, lambda b: b.endswith("_slicer")),
    ("ExtendedAE-*", "extendedae", 1, lambda b: b == "ex_emc_interface"),
    ("create_connected-*", "create_connected", 16, lambda b: b.startswith("dye_depot_") and b.endswith("_fan_dyeing_catalyst")),
    ("decocraft-*", "decocraft", 2, lambda b: b in ("picnic_basket", "picnic_basket_closed")),
)


def guarded(table, item):
    table.pop("conditions", None)  # Railways uses a legacy, ignored mod condition here.
    return {"neoforge:conditions": [{"type": "neoforge:item_exists", "item": item}], **table}


def jar(mods, pattern):
    path, = mods.glob(pattern + ".jar")
    return ZipFile(path)


def blocks(mods):
    for pattern, namespace, count, matches in RULES:
        with jar(mods, pattern) as archive:
            prefix = f"data/{namespace}/loot_table/blocks/"
            selected = [p for p in archive.namelist() if p.startswith(prefix) and p.endswith(".json")
                        and matches(p[len(prefix):-5])]
            if len(selected) != count:
                raise ValueError(f"Check {namespace} overrides against new pin: {len(selected)} != {count}")
            for name in sorted(selected):
                table = json.loads(archive.read(name))
                pool, = table["pools"]
                item = namespace + ":" + name[len(prefix):-5]
                basket = namespace == "decocraft"
                if basket:
                    item = "decocraft:picnic_basket_closed"
                if pool["entries"] != [{"type": "minecraft:item", "name": item}]:
                    raise ValueError(f"Unexpected drop in {name}")
                if basket:  # Both states return the visible item. Closed is a block state only.
                    item = pool["entries"][0]["name"] = "decocraft:picnic_basket"
                yield name[5:], guarded(table, item)


def piles(mods):
    # The generated eight-layer drop points at a block-only Dynamic Trees leaf.
    # Recover the eight layers with the same tools that recover layers one through seven.
    with jar(mods, "Immersive-weathering-*") as archive:
        template = archive.read("data/immersive_weathering/loot_table/blocks/oak_leaf_pile.json").decode()
    for kind in ("burnt", "smoldering"):
        name = f"burnt_dt/dynamic_{kind}_soul_leaf_pile"
        item = "immersive_weathering:" + name

        def restore(entry):
            if entry.get("name") == "minecraft:oak_leaves":
                entry.update(name=item, functions=[{"function": "minecraft:set_count", "count": 8, "add": False}])
            return entry

        table = json.loads(template.replace("oak_leaf_pile", name), object_hook=restore)
        yield f"immersive_weathering/loot_table/blocks/{name}.json", guarded(table, item)


def generate(mods):
    return {path: json.dumps(value, indent=2) + "\n" for path, value in (*blocks(mods), *piles(mods))}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mods", type=Path)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    tables = generate(args.mods)
    for path, text in tables.items():
        dest = DATA / path
        if args.check:
            if not dest.is_file() or dest.read_text() != text:
                raise SystemExit(f"Stale drop: {dest}")
        else:
            dest.parent.mkdir(parents=True, exist_ok=True)
            dest.write_text(text)
    print(f"{len(tables)} optional drops {'verified' if args.check else 'generated'}")
