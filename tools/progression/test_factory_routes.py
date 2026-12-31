"""Exercise the source-only contract for the retained Create routes and Otherside crushing."""
import json
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "datapacks/exile-progression/data"
FACTORY = "create_diamond_factory"


def recipe(mod, path):
    return json.loads((DATA / mod / "recipe" / (path + ".json")).read_text(encoding="utf-8"))


class FactoryRoutes(unittest.TestCase):
    def test_factory_is_retired_without_dangling_unlocks(self):
        self.assertFalse((DATA / FACTORY).exists())
        workshop = json.loads((DATA / "exile/technology/act7/workshop.json").read_text())
        self.assertTrue(workshop["unlocks"])
        self.assertFalse(any(k.startswith(FACTORY + ":") for k in workshop["unlocks"]))
        gate = ROOT / "docs/progression/ledger/materials.csv"
        self.assertNotIn(FACTORY + ":", gate.read_text())

    def test_washing_only_colored_terracotta(self):
        wash = recipe("exile", "factory/splashing_terracotta")
        self.assertEqual([{"type": "neoforge:difference", "base": {"tag": "minecraft:terracotta"},
                           "subtracted": {"item": "minecraft:terracotta"}}], wash["ingredients"])
        self.assertEqual([{"id": "minecraft:terracotta"}], wash["results"])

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
