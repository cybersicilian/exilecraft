import json
import unittest
from pathlib import Path

from balance import audit, vector
from motor import CHARGES, COKE, DUSTS, GRAPHITE
from parts import ADDITION, TAGS, sources
from stock import ASSETS, compile_stock

ROUTES = Path(__file__).with_name("motor_routes.json")


class MotorTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        symbols = json.loads((ASSETS / "makeup.json").read_text())["elements"]
        cls.bills = {k: vector(v, symbols.keys()) for k, v in compile_stock(ASSETS).items()}

    def test_provider_routes(self):
        rows = json.loads(ROUTES.read_text())
        self.assertEqual(len(rows), 32)
        for color in ("azure", "scarlet"):
            name = color + "_neodymium"
            folder = ADDITION.parents[2] / "mysticalagriculture/recipe/essence/exile_core"
            row = json.loads((folder / (name + ".json")).read_text())
            del row["neoforge:conditions"]
            rows[name] = row
        self.assertFalse(list(audit(rows, self.bills, TAGS, {})))
        self.assertEqual(self.bills["tfmg:magnet"], {"Fe": 256})
        self.assertIn("createaddition:servo_motor", self.bills)
        self.assertIn("exile_core:resonance_coil", self.bills)

    def test_coke_and_graphite(self):
        # Check upgraded hearth yields and the two-dust mixer without
        # borrowing elements from creosote. Full runtime fluid proof is separate.
        rows = {}
        for source in CHARGES:
            for output in COKE:
                rows[source + output] = {"type": "minecraft:blasting", "ingredient": {"item": source},
                                         "result": {"id": output, "count": 2}}
        path = ADDITION.parents[2] / "exile_core/recipe/gtnh/mixing/creosote_graphite.json"
        mix = json.loads(path.read_text())
        del mix["neoforge:conditions"]
        self.assertEqual(next(audit({"mix": mix}, self.bills, TAGS, {}))[2], "unsupported")
        fluid = mix["ingredients"].pop()
        self.assertEqual(fluid, {"type": "neoforge:tag", "tag": "c:creosote", "amount": 100})
        rows["mix"] = mix
        self.assertFalse(list(audit(rows, self.bills, TAGS, {})))
        for dust in DUSTS:
            self.assertEqual(self.bills[GRAPHITE]["C"], 2 * self.bills[dust]["C"])
        mix["results"][0]["count"] = 2
        self.assertEqual(next(audit({"mix": mix}, self.bills, TAGS, {}))[2], "unbalanced")

    def test_press_is_not_consumed(self):
        row = json.loads(ROUTES.read_text())["data/ae2/recipe/inscriber/logic_processor_print.json"]
        bills = self.bills.copy()
        row["result"]["id"] = "minecraft:iron_ingot"
        self.assertEqual(next(audit({"print": row}, bills, TAGS, {}))[2], "unbalanced")
        del bills["ae2:logic_processor_press"]
        self.assertEqual(next(audit({"print": row}, bills, TAGS, {}))[2], "missing")

    def test_machine_alternative(self):
        rows = sources()
        row = rows["oritech/recipe/assembler/magnet"]
        row["results"][0]["count"] += 1
        self.assertEqual(next(audit({"coil": row}, self.bills, TAGS, {}))[2], "unbalanced")
