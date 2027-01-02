"""Cross-check the large crafting patterns against the paid stock and the bench progression."""
from collections import Counter
import json
from pathlib import Path
import sys
import unittest

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE.parent / "multiblocks"))
import big_recipes as grids
import build
import gtnh
import installation_stock
import recipe_rules


def read(path):
    return json.loads(Path(path).read_text(encoding="utf-8"))


class LargeRecipes(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.specs = {r["id"]: r for r in grids.load_specs()}

    def test_next_bench_fits_its_predecessor(self):
        stations = ROOT / "mods/exile-core/src/main/resources/data/exile_core/recipe/station"
        for n, name in enumerate(("workbench", "engineering_bench", "grand_assembly_table"), start=3):
            with self.subTest(name=name):
                recipe = read(stations / (name + ".json"))
                self.assertEqual(grids.ring_of(recipe["pattern"]), n)
                self.assertNotIn("exile_core:station/" + name, self.specs)

    def test_effective_stations_after_ledger_defaults(self):
        targets = grids.ledger_targets(self.specs.values())
        rows = grids.offline_rows(build.read_rows()[0], targets)
        for item, (station, _) in targets.items():
            with self.subTest(item=item):
                self.assertEqual(rows[item]["station"], station)

        # An exact row can lose its station even when both rows agree on the act and skill.
        item = "hbm:rbmk_console"
        column = {"item": "hbm:rbmk_*", "station": ""}
        console = {"item": item, "station": grids.STATIONS[6]}
        self.assertIs(grids.offline_rows([console, column], {item})[item], column)
        self.assertIs(grids.offline_rows([column, console], {item})[item], console)

    def test_paired_costs_after_fitting(self):
        plans = {rid: plan for plan in installation_stock.fittings() for rid in plan.get("recipes", {})}
        rules = recipe_rules.load()
        for rid, spec in self.specs.items():
            with self.subTest(rid=rid):
                hand = read(grids.override_path(rid))
                path = grids.mech_path(spec)
                powered = read(path)
                mirror = recipe_rules.recipe_id(path, grids.DP)
                self.assertFalse(rules.removes(rid, hand))
                self.assertFalse(rules.removes(mirror, powered))
                self.assertIs(plans.get(rid), plans.get(mirror))
                if rid in plans:
                    plan = plans[rid]
                    self.assertEqual(plan["recipes"][rid], spec["item"])
                    self.assertEqual(plan["recipes"][mirror], spec["item"])
                    hand = installation_stock.adjusted(hand, plan, spec["item"])
                    powered = installation_stock.adjusted(powered, plan, spec["item"])
                for field in ("pattern", "key", "result"):
                    self.assertEqual(hand[field], powered[field])
                self.assertTrue(powered["accept_mirrored"])
                create = {"type": "neoforge:mod_loaded", "modid": "create"}
                guards = list(powered["neoforge:conditions"])
                self.assertIn(create, guards)
                if create not in hand.get("neoforge:conditions", []):
                    guards.remove(create)
                self.assertEqual(hand.get("neoforge:conditions", []), guards)

    def test_machinery_keeps_its_key_components(self):
        # Widening the frame or changing a switch must never replace a paid core.
        requirements = {
            "draconicevolution:reactor_prt_stab_frame": {"draconicevolution:wyvern_core": 1,
                                                         "#c:ingots/draconium_awakened": 1},
            "draconicevolution:grinder": {"create:mechanical_saw": 2, "draconicevolution:wyvern_energy_core": 1},
            "oritech:motor": {"oritech:magnetic_coil": 2, "create:precision_mechanism": 1},
            "ae2:pattern_access_terminal": {"#ae2:pattern_provider": 1},
            "createpropulsion:vector_thruster": {"#c:plates/platinum": 2, "createpropulsion:ion_thruster": 1},
        }
        by_item = {r["item"]: r for r in self.specs.values()}
        for item, required in requirements.items():
            with self.subTest(item=item):
                r = by_item[item]
                parts = Counter(r["key"][c] for row in r["pattern"] for c in row if c != " ")
                for part, count in required.items():
                    self.assertEqual(parts[part], count, part)

    def test_production_chains_after_installation_fitting(self):
        plans = {rid: plan for plan in installation_stock.fittings() for rid in plan.get("recipes", {})}
        for rid, required in {
            "create_submarine:water_thruster": {"create_submarine:pump_controller": 1},
            "create_submarine:decompression_chamber": {"create_submarine:pump_controller": 1},
            "oritech:crafting/laserarm": {"exile_frontier:drawsteel_ingot": 2, "exile_core:installation_beam_collimator": 1},
            "hbm:laser/silex": {"exile_core:installation_beam_collimator": 1},
            "oritech:crafting/deepdrill": {"exile_frontier:starborn_plate": 1, "exile_core:installation_bedrock_crown": 1},
            "exile_core:carbide_drill_head": {"superbwarfare:cemented_carbide_ingot": 3},
        }.items():
            spec = self.specs[rid]
            for path in (grids.override_path(rid), grids.mech_path(spec)):
                with self.subTest(path=path):
                    recipe = read(path)
                    if rid in plans:
                        recipe = installation_stock.adjusted(recipe, plans[rid], spec["item"])
                    parts = Counter(recipe["key"][c].get("item") for row in recipe["pattern"] for c in row if c != " ")
                    for part, count in required.items():
                        self.assertEqual(parts[part], count, part)
        crown = read(ROOT / "mods/exile-core/src/main/resources/data/exile_core/recipe/working_part"
                     / "engineering_bench/installation_bedrock_crown.json")
        self.assertEqual(crown["key"]["C"]["item"], "exile_core:carbide_drill_head")
        self.assertEqual("".join(crown["pattern"]).count("C"), 1)

    def test_material_swaps_survive_regeneration(self):
        parts = read(gtnh.CONF)["parts"]
        for rid in parts.keys() & self.specs.keys():
            with self.subTest(rid=rid):
                gtnh.check_grid_stock(self.specs[rid], parts[rid])
        grid = {"id": "test:gear", "key": {"A": "#c:plates/iron"}}
        spec = {"swap": {"#c:ingots/iron": "#c:plates/iron"}}
        gtnh.check_grid_stock(grid, spec)
        for material in ("#c:ingots/iron", "#c:plates/gold", ["#c:ingots/iron", "#c:plates/iron"]):
            with self.subTest(material=material), self.assertRaises(SystemExit):
                gtnh.check_grid_stock(dict(grid, key={"A": material}), spec)

    def test_alternate_bills_keep_the_batch_and_ring(self):
        base = {"item": "test:pump", "pattern": ["A  A"]}
        alt = dict(base, pattern=["BBBB"], alternate_of="test:pump")
        self.assertIsNone(grids.alternate_error(alt, base))
        for other in (None, alt, dict(base, item="test:gear"), dict(base, count=2), dict(base, pattern=["AA"])):
            with self.subTest(other=other):
                self.assertIsNotNone(grids.alternate_error(alt, other))


if __name__ == "__main__":
    unittest.main()
