"""Run with python3 -B tools/wiki/test_step_recipes.py."""
import json
import unittest
from pathlib import Path

import build
from advancements import Atlas, slug
from step_recipes import StepRecipes
from views import Site

ROOT = Path(__file__).resolve().parents[2]
EYE = "legendary_monsters:eye_of_air"
STEP = "exile_frontier:first_spark/cumulonimbus"


def site_with(recipes):
    return Site({"meta": {}, "pages": [], "guides": [], "items": {}, "fluids": {}, "tags": {},
                 "recipes": recipes}, lambda spec: None)


class RecipeHelpTests(unittest.TestCase):
    def test_locator_uses_pack_grid_in_tree_and_step(self):
        data = ROOT / "datapacks/exile-progression/data/legendary_monsters/recipe/eye_of_air.json"
        rows = []
        build.add_recipe(EYE, json.loads(data.read_text()), "legendary_monsters", rows)
        atlas = Atlas(site_with(rows))
        grid = next(atlas.recipes.choices(STEP))["g"]
        self.assertEqual([grid[0][1]["o"], grid[2][1]["o"]], [["minecraft:feather"]] * 2)
        self.assertEqual([grid[1][i]["tag"] for i in (0, 2)], ["c:ingots/silver"] * 2)
        self.assertEqual(grid[1][1]["o"], ["minecraft:ender_pearl"])
        self.assertEqual(sum(s is None for row in grid for s in row), 4)
        self.assertIn("3×3", atlas.about(STEP))
        tree = atlas.screen(atlas.roots[STEP])
        self.assertIn(f'hidden id="make-{slug(STEP)}"', tree)
        for html in (tree, atlas.hub(STEP)):
            self.assertIn('class="cgrid"', html)
            self.assertIn("2 × silver ingots", html)
            self.assertIn("ender pearl", html)

    def test_process_and_unordered_recipe(self):
        rows = []
        build.add_recipe("test:smelt", {"type": "minecraft:smelting", "ingredient": {"item": "test:ore"},
                         "result": {"id": "test:bar"}, "cookingtime": 100}, "test", rows)
        build.add_recipe("test:mix", {"type": "minecraft:crafting_shapeless", "ingredients": ["test:bar", "test:gem"],
                         "result": {"id": "test:ring"}}, "test", rows)
        build.add_recipe("test:bar", {"type": "minecraft:crafting_shapeless", "ingredients": ["test:bar"],
                         "result": {"id": "test:bar"}}, "test", rows)
        guide = StepRecipes(site_with(rows), {"step": ["test:bar", "test:ring", "test:ring"]})
        self.assertEqual(guide.section("missing"), "")
        self.assertEqual(guide.preview("missing", "none"), "")
        self.assertEqual(guide.preview("step", "step").count("<figure"), 1)
        html = guide.section("step")
        self.assertEqual(html.count("<figure"), 2)
        self.assertIn("Furnace · 100 ticks", html)
        self.assertIn("Shapeless", html)
        self.assertNotIn("cgrid", html)


if __name__ == "__main__":
    unittest.main()
