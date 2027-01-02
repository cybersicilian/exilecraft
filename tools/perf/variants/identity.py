"""Exact public names for the large wood families and a real component-based counterexample."""
import json
from pathlib import Path
import sys
from zipfile import ZipFile


def check(provider, read):
    def data(kind, key):
        return json.loads(read(f"data/exile_core/{kind}/{key}.json"))

    def family(tag):
        blocks = data("tags/block", tag)["values"]
        items = data("tags/item", tag)["values"]
        assert set(blocks) == set(items) and len(set(items)) == len(items), tag
        assert all(name.startswith("exile_core:") for name in blocks)
        return {name.split(":", 1)[1] for name in blocks}

    stumps = family("crafting_stumps")
    chests = family("pack_chests")
    barrels = family("pack_barrels")
    cases = family("specimen_cases")
    woods = {name.removesuffix("_chest") for name in chests}
    crates = {wood + "_crate" for wood in woods}
    assert barrels == {wood + "_barrel" for wood in woods}
    assert cases == {("specimen_case" if wood == "oak" else wood + "_specimen_case") for wood in woods}
    assert stumps == {wood + "_crafting_stump" for wood in woods - {"cactus"}}
    blocks = stumps | chests | barrels | cases | crates
    assert blocks
    outputs = set()
    for name in sorted(blocks):
        item = "exile_core:" + name
        definition = json.loads(read(f"assets/exile_core/blockstates/{name}.json"))
        assert json.loads(read(f"assets/exile_core/models/item/{name}.json"))
        loot = data("loot_table/blocks", name)
        assert item in [entry.get("name") for pool in loot["pools"] for entry in pool["entries"]], item
        if name in stumps:
            # LogStumps maps log -> stump. There is no generic oak recipe to substitute here.
            assert set(definition["variants"]) == {f"facing={axis}" for axis in ("east", "west", "north", "south")}
            assert all(value["model"] == f"exile_core:block/{name}" for value in definition["variants"].values())
            assert loot["random_sequence"] == "exile_core:blocks/" + name
            assert any(f["function"] == "minecraft:copy_components" and f["source"] == "block_entity"
                       and "exile_core:craft_cells" in f["include"]
                       for f in loot["pools"][0]["entries"][0]["functions"])
        else:
            assert data("recipe", name)["result"]["id"] == item, item
            outputs.add(item)
    print(provider, "self drops", len(blocks), "stumps carrying cells", len(stumps), "recipe outputs", len(outputs))
    return blocks, outputs


def main(repo, game):
    root = repo / "mods/exile-core/src/main/resources"
    with ZipFile(game / "mods/exile_core.jar") as archive:
        old_blocks, old_results = check("release", archive.read)
    blocks, results = check("source", lambda path: (root / path).read_bytes())
    assert old_blocks <= blocks and old_results <= results
    colors = {path.stem for path in (root / "data/exile_core/exile_core/dye_kind").glob("*.json")}
    dyes = [json.loads(path.read_bytes())["result"]
            for path in (root / "data/exile_core/recipe/wearable_dye").glob("*.json")]
    assert dyes and {recipe["id"] for recipe in dyes} == {"exile_core:wearable_dye"}
    kinds = {recipe["components"]["exile_core:dye_kind"] for recipe in dyes}
    assert kinds <= {"exile_core:" + color for color in colors}
    print("wearable dye recipes", len(dyes), "component values", len(kinds))


if __name__ == "__main__":
    if not __debug__:
        raise RuntimeError("Assertions must be enabled")
    main(*map(Path, sys.argv[1:]))
