"""Exercise the source-only contract for the renewable diamond line and Otherside crushing."""
import json
import unittest
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "datapacks/exile-progression/data"
FACTORY = "create_diamond_factory"
NS = FACTORY + ":"


def recipe(mod, path):
    return json.loads((DATA / mod / "recipe" / (path + ".json")).read_text(encoding="utf-8"))


class FactoryRoutes(unittest.TestCase):
    def test_factory_recipes_require_their_provider(self):
        for name in ("diamondrecipe", "freezeingotbaserecipe"):
            with self.subTest(recipe=name):
                conditions = recipe(FACTORY, name).get("neoforge:conditions")
                self.assertEqual(conditions, [{"type": "neoforge:mod_loaded", "modid": FACTORY}])

    def test_nickel_blanks(self):
        blanks = recipe(FACTORY, "freezeingotbaserecipe")
        slots = [blanks["key"][c] for row in blanks["pattern"] for c in row if c != " "]
        self.assertEqual([{"tag": "c:ingots/nickel"}] * 5, slots)
        self.assertEqual({"id": NS + "freezeingotbase", "count": 4}, blanks["result"])

    def test_sample_and_recovery(self):
        # Create processes one item per ingredient entry, regardless of an "amount" field.
        mix = recipe(FACTORY, "diamondrecipe")
        self.assertEqual("create:mixing", mix["type"])
        self.assertEqual("superheated", mix["heat_requirement"])
        for item in mix["ingredients"]:
            self.assertEqual({"item"}, set(item))
        self.assertEqual(Counter({NS + "polishedfreezequartz": 2, NS + "powderedfreeze": 2,
                                  "minecraft:diamond": 1}),
                         Counter(i["item"] for i in mix["ingredients"]))
        self.assertEqual([{"id": NS + "freezeingot", "count": 2},
                          {"id": "minecraft:diamond", "count": 2}], mix["results"])

    def test_otherside_recipes(self):
        ores = ("coal", "copper", "diamond", "gold", "iron", "lapis", "redstone")
        routes = [f"create/crushing/{stone}_{ore}_ore" for ore in ores
                  for stone in ("sculk_stone", "gloomslate")]
        routes += ["farmersdelight/cutting/" + log for log in ("echo_log", "echo_wood", "blooming_stem")]
        for route in routes:
            with self.subTest(route=route):
                path = "compatibility/" + route
                canonical = recipe("deeperdarker", path)
                self.assertFalse((DATA / "superbwarfare/recipe" / (path + ".json")).exists())
                if route.startswith("create/"):
                    self.assertEqual("create:crushing", canonical["type"])
                    self.assertGreater(canonical["processing_time"], 0)
                    self.assertNotIn("processingTime", canonical)
                else:
                    self.assertEqual("farmersdelight:cutting", canonical["type"])


if __name__ == "__main__":
    unittest.main()
