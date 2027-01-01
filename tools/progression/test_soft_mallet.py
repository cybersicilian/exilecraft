"""The first mallet can be made with two sticks, a bare blade and a hammerstone."""
import csv
import json
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "mods/exile-core/src/main/resources/data/exile_core"
DATA = ROOT / "mods/exile-tinkers/src/main/resources/data"
TINKERS = DATA / "exile_tinkers"
STUMP = "exile_core:crafting_stump"
HEAD = "tconstruct:hammer_head"
HANDLE = "tconstruct:tool_handle"
MALLET = "exile_tinkers:soft_mallet"


def read(path: Path) -> dict:
    return json.loads(path.read_text(encoding="utf-8"))


class SoftMallet(unittest.TestCase):
    def test_starting_equipment_and_heavy_tool_gates(self):
        with (ROOT / "docs/progression/ledger/gear.csv").open(newline="") as src:
            ledger = {r["item"]: r for r in csv.DictReader(src)}
        table = {r["id"]: r for r in read(CORE / "exile/progression/gear.json")["entries"]}
        for item, act, level, station in (
            (HEAD, 0, 1, "exile_tinkers:carving"),
            (HANDLE, 0, 1, "exile_tinkers:carving"),
            (MALLET, 0, None, STUMP),
            ("tconstruct:large_plate", 1, 5, "tconstruct:smeltery_controller"),
            ("tconstruct:sledge_hammer", 1, 5, STUMP),
        ):
            with self.subTest(item=item):
                expected = {"act": act, "level": level, "skill": "smithing" if level else None,
                            "station": station, "change": "keep"}
                for key, value in expected.items():
                    self.assertEqual(ledger[item][key], "" if value is None else str(value), key)
                    self.assertEqual(table[item].get(key), value, key)

    def test_stick_to_stump(self):
        cuts = TINKERS / "exile/knapping"
        stock = read(cuts / "stones/stick.json")
        self.assertTrue(stock["knappable"])
        self.assertEqual(stock["material"], "tconstruct:wood")
        parts = []
        for name in ("carved_hammer_head", "tool_handle"):
            cut = read(cuts / (name + ".json"))
            self.assertIn(stock["medium"], cut["media"])
            self.assertIn(stock["material"], cut.get("materials", [stock["material"]]))
            parts.append(cut["result"])
        self.assertEqual(parts, [HEAD, HANDLE])
        definition = read(TINKERS / "tinkering/tool_definitions/soft_mallet.json")
        stats = next(m for m in definition["modules"] if m["type"] == "tconstruct:part_stats")
        self.assertEqual(stats["parts"], parts)
        recipe = read(TINKERS / "recipe/tools/building/soft_mallet.json")
        self.assertEqual(recipe["type"], "tconstruct:tool_building")
        self.assertEqual(recipe["result"], MALLET)
        self.assertIn(MALLET, read(DATA / "exile_core/tags/item/tools/soft_mallets.json")["values"])
        self.assertIn("#exile_core:crafting_stumps", [v.get("id") if isinstance(v, dict) else v
                      for v in read(TINKERS / "tags/block/assembly_benches.json")["values"]])

    def test_first_mallet_directions_need_only_starting_items(self):
        routes = read(ROOT / "tools/multiblocks/frame_sources.json")
        self.assertCountEqual(routes[HEAD]["requires"], ["minecraft:stick", "tconstruct:small_blade"])
        self.assertCountEqual(routes[MALLET]["requires"], [HEAD, HANDLE, "exile_core:oak_crafting_stump",
                                                          "exile_tinkers:loose_stone"])
        gates = {r["id"]: r for family in ("gear", "vanilla")
                 for r in read(CORE / f"exile/progression/{family}.json")["entries"]}
        for key in (HEAD, HANDLE, MALLET):
            for item in routes[key]["requires"]:
                with self.subTest(item=item):
                    self.assertEqual(gates[item]["act"], 0)
                    self.assertLessEqual(gates[item].get("level", 1), 1)
                    self.assertEqual(gates[item]["change"], "keep")
