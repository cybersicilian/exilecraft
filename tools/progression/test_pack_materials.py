"""Negative controls for pack material choices, act gates and local provider discovery."""
import csv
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

    def test_csv_shows_repeated_slots_and_the_first_complete_material_act(self):
        inv = self.inventory(self.COIL, "#test:sheet", self.WOOD, self.WOOD)
        with TemporaryDirectory() as folder:
            path = Path(folder) / "report.csv"
            materials.write_grids(inv, path)
            with path.open() as data:
                row, = csv.DictReader(data)
            self.assertEqual(row["Recipe"], self.RID)
            self.assertEqual(row["Requirement"], "pack required")
            self.assertEqual(row["First Material Act"], "1")
            self.assertEqual([row[k + " Slots"] for k in ("Vanilla", "Flexible", "Pack", "Unresolved")],
                             ["2", "1", "1", "0"])
            self.assertIn("2 × minecraft:stick", row["Ingredients"])
            self.assertIn("#test:sheet", row["Ingredients"])
            inv.pack.cut[self.COIL] = "retired"
            materials.write_grids(inv, path)
            with path.open() as data:
                row, = csv.DictReader(data)
            self.assertEqual((row["Requirement"], row["First Material Act"]), ("unresolved", ""))

    def test_cut_hidden_and_disabled_providers_do_not_count(self):
        inv = self.inventory("#test:sheet")
        inv.pack.cut[self.PARCHMENT] = "retired"
        self.assertEqual(dict(materials.grids(inv))[self.RID], "vanilla only")
        inv.pack.last[self.PAPER]["change"] = "hide"
        self.assertEqual(dict(materials.grids(inv))[self.RID], "unresolved")
        inv.pack.enabled = lambda row: False
        self.assertFalse(list(materials.grids(inv)))
        self.assertTrue(materials.equipment(inv, self.RID))

    def test_component_predicate_keeps_its_base_item(self):
        inv = self.inventory(self.PAPER)
        row = inv.pack.recipes[self.RID]
        row["ingredients"] = [{"type": "neoforge:components", "items": self.PAPER,
                               "components": {"minecraft:damage": 1}}]
        self.assertEqual(materials.bill(inv, row), [{self.PAPER}])
        self.assertIn("components", row["ingredients"][0])

    def test_first_complete_bill_uses_the_earliest_live_alternative_per_slot(self):
        inv = self.inventory("#test:sheet", "#test:metal")
        self.assertFalse(materials.equipment(inv, self.RID))
        inv.pack.last[self.COIL]["change"] = "merge"
        self.assertIn("Act 3", materials.equipment(inv, self.RID)[0])
        inv.pack.last[self.LENS]["act"] = "0"
        self.assertIn("Act 0", materials.equipment(inv, self.RID)[0])
        inv.pack.last[self.LENS]["act"] = "?"
        self.assertIn("no dated source", materials.equipment(inv, self.RID)[0])

    def test_a_general_paper_role_cannot_be_the_only_pack_gate(self):
        inv = self.inventory(self.WOOD, "#test:sheet")
        self.assertIn("pack stock", materials.equipment(inv, self.RID)[0])
        self.assertTrue(materials.equipment(inv, "exile_tinkers:gun_perk/missing"))

    def test_workshop_roles_match_even_if_a_powered_batch_changes_size(self):
        role = "#c:rods/wooden"
        hand, drive = "mill:ladder", "exile_core:workshop/mill/ladder"
        inv = self.inventory(self.COIL)
        inv.pack.recipes[hand] = grid("mill:ladder", 1, role)
        inv.pack.recipes[drive] = grid("mill:ladder", 2, role, role)
        self.assertFalse(list(materials.paired_roles(inv)))
        inv.pack.recipes[drive] = grid("mill:ladder", 2, self.WOOD, role)
        self.assertIn(role, next(materials.paired_roles(inv)))
        inv.pack.recipes[drive] = grid("mill:ladder", 2, self.WOOD)
        self.assertIn(role, next(materials.paired_roles(inv)))

    def test_an_independent_deployer_keeps_the_wood_options_of_its_hand_product(self):
        role, product = "#c:rods/wooden", "craft:envelope"

        def run(hand, machine, target=product):
            deploy = {"type": "create:deploying", "ingredients": grid(target, 1, machine)["ingredients"],
                      "results": [{"id": target, "count": 3}]}
            inv = fixture([], {"craft:envelope": grid(product, 4, hand), "other:deploy": deploy})
            return list(materials.independent_routes(inv))

        self.assertFalse(run(role, role))
        self.assertFalse(run(role, self.WOOD, "craft:other"))
        self.assertFalse(run(role, self.COIL))
        self.assertIn(role, run(role, self.WOOD)[0])
        self.assertIn(role, run(self.WOOD, role)[0])

    def test_powered_travel_gear_needs_the_whole_hand_bill(self):
        inv = self.inventory(self.COIL, self.WOOD)
        name = "test_glider"
        target = "exile_core:" + name
        inv.pack.items.add(target)
        inv.pack.last[target] = {"act": "1", "change": "keep"}
        hand = inv.pack.recipes["exile_core:gadget/" + name] = {
            "type": "exile_core:shaped", "pattern": ["WCCW"], "result": {"id": target},
            "key": {"C": {"item": self.COIL}, "W": {"item": self.WOOD}}}
        drive = "exile_core:mechanical/gadget/" + name
        self.assertIn("missing", materials.device(inv, name)[0])
        inv.pack.recipes[drive] = dict(hand, type="create:mechanical_crafting")
        self.assertFalse(materials.device(inv, name))
        inv.pack.recipes[drive]["pattern"] = ["WC W"]
        self.assertIn("layout", materials.device(inv, name)[0])
        inv.pack.recipes[drive]["pattern"] = hand["pattern"]
        inv.pack.recipes[drive]["key"] = {**hand["key"], "W": {"item": self.PAPER}}
        self.assertIn("stock", materials.device(inv, name)[0])

    def test_one_surviving_tag_member_does_not_cover_a_lost_source(self):
        inv = self.inventory(self.PAPER)
        options = {"test:sheet": [self.PAPER, self.PARCHMENT]}
        self.assertFalse(list(materials.alternatives(inv, options)))
        inv.pack.last[self.PARCHMENT]["change"] = "hide"
        self.assertIn(self.PARCHMENT, next(materials.alternatives(inv, options)))
        inv.pack.last[self.PARCHMENT]["change"] = "keep"
        self.assertIn(self.LENS, next(materials.alternatives(inv, {"test:sheet": [self.LENS]})))

    def test_big_trinkets_require_their_own_mechanical_pair(self):
        inv = self.inventory(self.COIL, self.WOOD)
        item = "exile_core:test_mask"
        inv.pack.items.add(item)
        inv.pack.last[item] = {"act": "1", "change": "keep"}
        hand = inv.pack.recipes["exile_core:trinket/test_mask"] = {
            "type": "exile_core:shaped", "pattern": ["WC CW"], "result": {"id": item},
            "key": {"C": {"item": self.COIL}, "W": {"item": self.WOOD}}}
        drive = dict(hand, type="create:mechanical_crafting")
        inv.pack.recipes["exile_core:mechanical/gadget/test_mask"] = drive
        self.assertIn("missing", materials.device(inv, "test_mask", "trinket")[0])
        inv.pack.recipes["exile_core:mechanical/trinket/test_mask"] = drive
        self.assertFalse(materials.device(inv, "test_mask", "trinket"))

    def test_direct_recipe_has_a_single_namespace(self):
        inv = self.inventory(self.COIL)
        inv.pack.recipes[self.FITTING] = inv.pack.recipes[self.RID]
        self.assertFalse(materials.equipment(inv, self.FITTING))
        inv.pack.recipes[self.FITTING]["result"]["id"] = "other:test_fitting"
        self.assertTrue(materials.equipment(inv, self.FITTING))

    def test_equipment_cannot_multiply_or_misdirect_the_output(self):
        inv = self.inventory(self.COIL)
        for result in [{"id": self.WOOD}, {"id": self.FITTING, "count": 2}]:
            inv.pack.recipes[self.RID]["result"] = result
            self.assertIn("produce one", materials.equipment(inv, self.RID)[0])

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
