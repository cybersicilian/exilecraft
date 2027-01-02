import json
import unittest
from balance import audit, vector
from capture_pigments import SOURCE
from stock import ASSETS, compile_stock


class Pigments(unittest.TestCase):
    def test_alternatives_and_rare_drops(self):
        recipes = json.loads(SOURCE.read_text())
        self.assertEqual(sum(k.startswith("data/minecraft/") for k in recipes), 39)
        self.assertEqual(len(recipes), 71)
        elements = json.loads((ASSETS / "makeup.json").read_text())["elements"]
        bills = {k: vector(v, elements.keys()) for k, v in compile_stock(ASSETS).items()}
        self.assertEqual(list(audit(recipes, bills, {}, {})), [])
        # Previously the third magenta route could mint carbon and calcium,
        # and the mill could recover twice the input's mineral content.
        bills["minecraft:magenta_dye"]["Ca"] += 1
        bills["minecraft:bone"] = {s: 3 * n for s, n in bills["minecraft:bone_meal"].items()}
        failures = {k for k, _, error, _ in audit(recipes, bills, {}, {}) if error == "unbalanced"}
        self.assertIn("data/minecraft/recipe/magenta_dye_from_blue_red_pink.json", failures)
        self.assertIn("data/create/recipe/milling/bone.json", failures)
