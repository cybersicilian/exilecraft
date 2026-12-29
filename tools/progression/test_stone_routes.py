"""Guard the basic stone exception before reaching an industrial ore line."""
import json
import unittest
from pathlib import Path

import recipe_rules

DATA = Path(__file__).resolve().parents[2] / "datapacks/exile-progression/data"


class StoneRoutes(unittest.TestCase):
    def test_gravel_wash(self):
        recipe = json.loads((DATA / "create/recipe/splashing/gravel.json").read_text())
        self.assertEqual(recipe["type"], "create:splashing")
        self.assertEqual(recipe["ingredients"], [{"item": "minecraft:gravel"}])
        self.assertEqual(recipe["results"], [{"chance": 0.25, "id": "minecraft:flint"}])

    def test_bulk_processes(self):
        rules = recipe_rules.load()
        for recipe in (
            "create:haunting/soul_sand", "create:mixing/lava_from_cobble",
            "dndesires:crafting/gold_mixer", "dndesires:crafting/industrial_fan",
            "dndesires:crafting/fan_catalyst/sanding_sail",
            "dndesires:crafting/fan_catalyst/freezing_sail",
            "dndesires:hydraulic_compacting/cobblestone_gen",
            "dndesires:hydraulic_compacting/stone_gen",
            "dndesires:hydraulic_compacting/basalt_gen",
        ):
            self.assertTrue(rules.removes_by_id(recipe), recipe)
        for recipe in (
            "create:milling/cobblestone", "create:crushing/gravel", "create:splashing/gravel",
            "create_connected:item_application/sanding_catalyst_from_empty",
            "create_connected:item_application/freezing_catalyst_from_empty",
            "dndesires:crafting/hydraulic_press", "dndesires:hydraulic_compacting/tuff",
        ):
            self.assertFalse(rules.removes_by_id(recipe), recipe)


if __name__ == "__main__":
    unittest.main()
