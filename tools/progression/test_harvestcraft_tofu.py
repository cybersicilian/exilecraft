"""Keep the two tofu meats distinct through the three cooking stations."""
import json
from pathlib import Path
import unittest

import recipe_rules


class TofuCookingTest(unittest.TestCase):
    def test_station_overrides(self):
        rules = recipe_rules.load()
        namespace = "pamhc2foodextended"
        folder = Path(recipe_rules.DP) / namespace / "recipe"
        for food, stations in (("tofabbit", ("campfire", "forge", "smoker")), ("tofacon", ("campfire",))):
            for station in stations:
                name = f"cooked{food}item_{station}"
                with self.subTest(recipe=name):
                    entry = json.loads((folder / (name + ".json")).read_text())
                    kind, ticks = {"campfire": ("campfire_cooking", 600),
                                   "forge": ("smelting", 200), "smoker": ("smoking", 100)}[station]
                    self.assertEqual(entry["type"], "minecraft:" + kind)
                    self.assertEqual(entry["ingredient"], {"item": f"{namespace}:raw{food}item"})
                    self.assertEqual(entry["result"], {"id": f"{namespace}:cooked{food}item"})
                    self.assertEqual(entry["cookingtime"], ticks)
                    self.assertEqual(entry["experience"], 0.35)
                    self.assertFalse(rules.removes(f"{namespace}:{name}", entry))
