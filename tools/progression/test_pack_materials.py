"""Negative controls for pack material choices, act gates and local provider discovery."""
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

from manufacturing import pack_materials as materials
from test_manufacturing import fixture, grid
import world


class PackMaterialsTest(unittest.TestCase):
    WOOD = "minecraft:stick"
    PAPER = "minecraft:paper"
    PARCHMENT = "exile_core:parchment"
    COIL = "createaddition:iron_wire"
    LENS = "exile_core:focus_lens"
    FITTING = "exile_tinkers:test_fitting"
    RID = "exile_tinkers:gun_perk/test_fitting"

    def inventory(self, *parts):
        dates = {self.WOOD: 0, self.PAPER: 0, self.PARCHMENT: 0, self.COIL: 1, self.LENS: 3, self.FITTING: 1}
        inv = fixture(dates, {self.RID: grid(self.FITTING, 1, *parts)},
                      {"test:sheet": [self.PARCHMENT, self.PAPER], "test:metal": [self.LENS, self.COIL]})
        inv.pack.last = {i: {"change": "keep", "act": str(a)} for i, a in dates.items()}
        return inv

    def test_classify_each_slot_instead_of_counting_namespaces(self):
        for parts, expected in [([self.WOOD, self.PAPER], "vanilla only"),
                                ([self.WOOD, "#test:sheet"], "vanilla possible"),
                                (["#test:metal", "#test:sheet"], "pack required"),
                                (["#test:absent", self.COIL], "unresolved")]:
            with self.subTest(parts=parts):
                self.assertEqual(dict(materials.grids(self.inventory(*parts))), {self.RID: expected})

    def test_cut_hidden_and_disabled_providers_do_not_count(self):
        inv = self.inventory("#test:sheet")
        inv.pack.cut[self.PARCHMENT] = "retired"
        self.assertEqual(dict(materials.grids(inv))[self.RID], "vanilla only")
        inv.pack.last[self.PAPER]["change"] = "hide"
        self.assertEqual(dict(materials.grids(inv))[self.RID], "unresolved")
        inv.pack.enabled = lambda row: False
        self.assertFalse(list(materials.grids(inv)))
        self.assertTrue(materials.fitting(inv, self.RID))

    def test_component_predicate_keeps_its_base_item(self):
        inv = self.inventory(self.PAPER)
        row = inv.pack.recipes[self.RID]
        row["ingredients"] = [{"type": "neoforge:components", "items": self.PAPER,
                               "components": {"minecraft:damage": 1}}]
        self.assertEqual(materials.bill(inv, row), [{self.PAPER}])
        self.assertIn("components", row["ingredients"][0])

    def test_first_complete_bill_uses_the_earliest_live_alternative_per_slot(self):
        inv = self.inventory("#test:sheet", "#test:metal")
        self.assertFalse(materials.fitting(inv, self.RID))
        inv.pack.last[self.COIL]["change"] = "merge"
        self.assertIn("Act 3", materials.fitting(inv, self.RID)[0])
        inv.pack.last[self.LENS]["act"] = "0"
        self.assertIn("Act 0", materials.fitting(inv, self.RID)[0])
        inv.pack.last[self.LENS]["act"] = "?"
        self.assertIn("no dated source", materials.fitting(inv, self.RID)[0])

    def test_a_general_paper_role_cannot_be_the_only_pack_gate(self):
        inv = self.inventory(self.WOOD, "#test:sheet")
        self.assertIn("pack stock", materials.fitting(inv, self.RID)[0])
        self.assertTrue(materials.fitting(inv, "exile_tinkers:gun_perk/missing"))

    def test_routes_allow_raw_stock_but_need_a_reachable_pack_input(self):
        inv = self.inventory(self.WOOD)
        row = {"act": 1, "feed": {"item": self.WOOD}, "extra": {"item": self.COIL}}
        self.assertFalse(list(materials.route(inv.pack, "test", row)))
        for item, error in [(self.PAPER, "both inputs"), (self.LENS, "Act 3"), ("test:gone", "no active")]:
            row["extra"]["item"] = item
            self.assertIn(error, next(materials.route(inv.pack, "test", row)))

    def test_source_index_follows_pack_version_and_loader(self):
        with TemporaryDirectory() as folder, patch.object(world, "ROOT", folder):
            root = Path(folder)
            (root / "pack").mkdir()
            (root / "pack/pack.toml").write_text('[versions]\nminecraft = "1.2.3"\n')
            active = ["main/resources", "generated/resources", "main/resources-1.2.3",
                      "generated-1.2.3/resources", "generated-1.2.3/neoforge-resources"]
            inactive = ["main/resources-1.0", "generated-1.0/resources", "generated-1.2.3/forge-resources"]
            src = root / "mods/example/src"
            for name in active + inactive:
                (src / name).mkdir(parents=True)
            self.assertEqual(set(world.our_resources()), {str(src / name) for name in active})


if __name__ == "__main__":
    unittest.main()
