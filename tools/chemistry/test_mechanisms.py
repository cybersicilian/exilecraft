import json
import unittest
from pathlib import Path

from balance import audit, vector
from mechanisms import SOURCE, TAGS
from stock import ASSETS, compile_stock

STANDARD = "create/recipe/sequenced_assembly/precision_mechanism.json"
PACK = Path(__file__).resolve().parents[2] / "datapacks/exile-progression/data"


class MechanismTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        symbols = json.loads((ASSETS / "makeup.json").read_text())["elements"]
        cls.bills = {k: vector(v, symbols.keys()) for k, v in compile_stock(ASSETS).items()}

    def setUp(self):
        self.rows = json.loads(SOURCE.read_text())

    def test_routes(self):
        self.assertEqual(len(self.rows), 49)
        self.assertEqual(json.loads((PACK / STANDARD).read_text()), self.rows[STANDARD])
        for key, row in self.rows.items():
            if (PACK / key).is_file():
                current = json.loads((PACK / key).read_text())
                current.pop("neoforge:conditions", None)
                current.pop("_comment", None)
                self.assertEqual(current, row)
        self.assertFalse(list(audit(self.rows, self.bills, TAGS, {})))
        self.assertEqual(6 * self.bills["create:shaft"]["Si"], self.bills["create:andesite_alloy"]["Si"])

    def test_exclusive_salvage(self):
        row = self.rows[STANDARD]
        self.assertEqual(sum(x.get("chance", 1) for x in row["results"]), 150)
        for key in ("minecraft:iron_ingot", "minecraft:clock", "create:crushed_raw_gold"):
            row["results"][-1] = {"id": key}
            self.assertEqual(next(audit({"r": row}, self.bills, TAGS, {}))[2], "unbalanced")
        row["results"][-1] = {"id": "minecraft:iron_nugget", "count": 5}
        row["loops"] = 4
        self.assertEqual(next(audit({"r": row}, self.bills, TAGS, {}))[2], "unbalanced")

    def test_workpiece_cannot_borrow_later_inputs(self):
        row = self.rows[STANDARD]
        self.assertEqual(row["ingredient"], {"tag": "c:plates/gold"})
        row["sequence"][0], row["sequence"][2] = row["sequence"][2], row["sequence"][0]
        self.assertEqual(next(audit({"r": row}, self.bills, TAGS, {}))[2], "unbalanced")

    def test_unknown_step_and_workpiece(self):
        row = self.rows[STANDARD]
        bills = dict(self.bills)
        del bills[row["transitional_item"]["id"]]
        self.assertEqual(next(audit({"r": row}, bills, TAGS, {}))[2], "missing")
        row["sequence"][0]["keep_held_item"] = True
        self.assertEqual(next(audit({"r": row}, self.bills, TAGS, {}))[2], "unsupported")
