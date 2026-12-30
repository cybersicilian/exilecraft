"""Keep the two tofu meats distinct through the three cooking stations."""
import json
import hashlib
import os
from pathlib import Path
import unittest
import zipfile

import recipe_rules


class TofuCookingTest(unittest.TestCase):
    def assert_route(self, rules, food, station, entry):
        namespace = "pamhc2foodextended"
        name = f"cooked{food}item_{station}"
        kind, ticks = {"campfire": ("campfire_cooking", 600),
                       "forge": ("smelting", 200), "smoker": ("smoking", 100)}[station]
        self.assertEqual(entry["type"], "minecraft:" + kind)
        self.assertEqual(entry["ingredient"], {"item": f"{namespace}:raw{food}item"})
        self.assertEqual(entry["result"], {"id": f"{namespace}:cooked{food}item"})
        self.assertEqual(entry["cookingtime"], ticks)
        self.assertEqual(entry["experience"], 0.35)
        self.assertFalse(rules.removes(f"{namespace}:{name}", entry))

    def test_station_overrides(self):
        rules = recipe_rules.load()
        namespace = "pamhc2foodextended"
        folder = Path(recipe_rules.DP) / namespace / "recipe"
        for food, stations in (("tofabbit", ("campfire", "forge", "smoker")), ("tofacon", ("campfire",))):
            for station in stations:
                name = f"cooked{food}item_{station}"
                with self.subTest(recipe=name):
                    entry = json.loads((folder / (name + ".json")).read_text())
                    self.assert_route(rules, food, station, entry)

    @unittest.skipUnless(os.environ.get("HARVESTCRAFT_FOOD_EXTENDED_JAR"), "pinned jar not supplied")
    def test_effective_family(self):
        jar = Path(os.environ["HARVESTCRAFT_FOOD_EXTENDED_JAR"])
        self.assertEqual(hashlib.sha1(jar.read_bytes()).hexdigest(), "0cf7f668fdedef93446f33215484913991185102")
        rules = recipe_rules.load()
        folder = Path(recipe_rules.DP) / "pamhc2foodextended" / "recipe"
        with zipfile.ZipFile(jar) as archive:
            for food in ("tofabbit", "tofacon"):
                for station in ("campfire", "forge", "smoker"):
                    name = f"cooked{food}item_{station}.json"
                    with self.subTest(recipe=name):
                        override = folder / name
                        raw = override.read_bytes() if override.exists() else archive.read(
                            f"data/pamhc2foodextended/recipe/{name}")
                        self.assert_route(rules, food, station, json.loads(raw))
