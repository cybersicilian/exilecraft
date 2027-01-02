from pathlib import Path
import json
import unittest
from balance import audit, vector
from stock import ASSETS, compile_stock

ROOT = Path(__file__).resolve().parents[2]
CREATE = ROOT / "datapacks/exile-progression/data/create/recipe"


class Sediment(unittest.TestCase):
    def test_recovery_branches(self):
        symbols = set(json.loads((ASSETS / "makeup.json").read_text())["elements"])
        bills = {key: vector(row, symbols) for key, row in compile_stock(ASSETS).items()}
        paths = ("splashing/gravel", "splashing/sand", "crushing/gravel")
        rows = {path: json.loads((CREATE / (path + ".json")).read_text()) for path in paths}
        self.assertEqual(rows["crushing/gravel"]["results"][0], {"id": "minecraft:sand"})
        self.assertEqual(bills["minecraft:stone"], bills["minecraft:cobblestone"])
        self.assertEqual(bills["minecraft:stone"], bills["minecraft:gravel"])
        self.assertFalse(list(audit(rows, bills, {}, {})))
        for path in paths:
            rows[path]["results"].append({"id": "minecraft:clay_ball", "chance": 0.05})
            self.assertTrue(any("H" in error[3] for error in audit(rows, bills, {}, {})))
            rows[path]["results"].pop()
        rows["crushing/gravel"]["results"][-1]["count"] = 2
        self.assertTrue(any("Si" in error[3] for error in audit(rows, bills, {}, {})))


if __name__ == "__main__":
    unittest.main()
