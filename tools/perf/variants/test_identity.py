"""Regression checks for the variant identity audit (#3865)."""
import json
import unittest

from identity import check


def fixture():
    data = {}

    def put(path, value):
        data[path] = json.dumps(value).encode()

    families = {
        "crafting_stumps": ["oak_crafting_stump"],
        "pack_chests": ["oak_chest", "cactus_chest"],
        "pack_barrels": ["oak_barrel", "cactus_barrel"],
        "specimen_cases": ["specimen_case", "cactus_specimen_case"],
    }
    for tag, names in families.items():
        for kind in ("block", "item"):
            put(f"data/exile_core/tags/{kind}/{tag}.json", {"values": ["exile_core:" + name for name in names]})
    names = set(sum(families.values(), [])) | {"oak_crate", "cactus_crate"}
    for name in names:
        item = "exile_core:" + name
        entry = {"name": item}
        if name == "oak_crafting_stump":
            entry["functions"] = [{"function": "minecraft:copy_components", "source": "block_entity",
                                   "include": ["exile_core:craft_cells"]}]
            state = {"variants": {f"facing={direction}": {"model": f"exile_core:block/{name}"}
                                  for direction in ("east", "west", "north", "south")}}
        else:
            state = {"variants": {}}
            put(f"data/exile_core/recipe/{name}.json", {"result": {"id": item}})
        put(f"assets/exile_core/blockstates/{name}.json", state)
        put(f"assets/exile_core/models/item/{name}.json", {"parent": "minecraft:item/generated"})
        put(f"data/exile_core/loot_table/blocks/{name}.json",
            {"random_sequence": "exile_core:blocks/" + name, "pools": [{"entries": [entry]}]})
    return data


class IdentityAuditTest(unittest.TestCase):
    def test_preserves_exact_family_outputs_and_stump_components(self):
        data = fixture()
        blocks, outputs = check("fixture", data.__getitem__)
        self.assertIn("specimen_case", blocks)  # Oak keeps its legacy ID.
        self.assertIn("exile_core:cactus_crate", outputs)
        self.assertNotIn("exile_core:oak_crafting_stump", outputs)

        path = "data/exile_core/loot_table/blocks/oak_crafting_stump.json"
        loot = json.loads(data[path])
        loot["pools"][0]["entries"][0]["functions"][0]["include"] = []
        data[path] = json.dumps(loot).encode()
        with self.assertRaises(AssertionError):
            check("missing components", data.__getitem__)

    def test_rejects_recipe_identity_change(self):
        data = fixture()
        path = "data/exile_core/recipe/cactus_crate.json"
        data[path] = json.dumps({"result": {"id": "exile_core:oak_crate"}}).encode()
        with self.assertRaises(AssertionError):
            check("wrong output", data.__getitem__)


if __name__ == "__main__":
    unittest.main()
