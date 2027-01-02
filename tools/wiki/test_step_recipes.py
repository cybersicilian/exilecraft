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
            self.assertIn("2 × Any Silver Ingot", html)
            self.assertIn("ender pearl", html)

    def test_sail_grid_beats_an_item_named_conversion(self):
        item = "create:white_sail"
        rows = []
        build.add_recipe(item, {"type": "minecraft:crafting_shapeless",
                         "ingredients": [{"item": "simulated:white_symmetric_sail"}],
                         "result": {"id": item}}, "simulated", rows)
        build.add_recipe("create:crafting/kinetics/white_sail", {
            "type": "minecraft:crafting_shaped", "pattern": ["WS", "SA"],
            "key": {"W": {"tag": "minecraft:wool"}, "S": {"item": "minecraft:stick"},
                    "A": {"item": "create:andesite_alloy"}},
            "result": {"id": item, "count": 2}}, "create", rows)
        for recipes in (rows, rows[::-1], rows[:1]):
            guide = StepRecipes(site_with(recipes), {"sails": [item]})
            recipe, = guide.choices("sails")
            if len(recipes) == 1:
                self.assertEqual(recipe["id"], item)
            else:
                self.assertEqual(recipe["g"][0][0]["tag"], "minecraft:wool")
                self.assertEqual(recipe["out"][0]["n"], 2)

    def test_alloy_label_accepts_both_nuggets(self):
        name = "crafting/materials/andesite_alloy"
        path = ROOT / f"datapacks/exile-progression/data/create/recipe/{name}.json"
        rows = []
        build.add_recipe("create:" + name, json.loads(path.read_text()), "create", rows)
        guide = StepRecipes(site_with(rows), {"alloy": ["create:andesite_alloy"]})
        self.assertIn("2 × Any Iron Nugget or Any Copper Nugget", guide.section("alloy"))

    def test_retired_furnaces_and_mixed_ingredients(self):
        rows = []
        for kind in ("smelting", "blasting"):
            build.add_recipe("test:" + kind, {"type": "minecraft:" + kind, "ingredient": "minecraft:raw_iron",
                             "result": {"id": "minecraft:iron_ingot"}}, "test", rows)
        build.add_recipe("test:glass", {"type": "minecraft:smelting", "ingredient": "minecraft:sand",
                         "result": {"id": "minecraft:glass"}}, "test", rows)
        rules = {key: build.recipe_rules.IdPatterns() for key in ("metal", "refuse", "built_only")}
        hearth, kiln = build.RI.thermal_routes(rows, rules, set())
        self.assertEqual(hearth["id"], "exile_core:thermal/test/blasting")
        self.assertEqual(hearth["st"], "Blast Furnace Hearth")
        self.assertEqual(kiln["st"], "Kiln")
        self.assertEqual((hearth["time"], kiln["time"]), (200, 8000))
        removed = {"minecraft:furnace", "minecraft:blast_furnace"}
        mixed = {"in": [{"o": ["minecraft:furnace", "minecraft:iron_ingot"]}], "out": [{"o": ["test:bar"]}]}
        self.assertTrue(build.RI.available(mixed, removed))
        self.assertEqual(mixed["in"][0]["o"], ["minecraft:iron_ingot"])
        self.assertFalse(build.RI.available({"in": [{"o": ["minecraft:furnace"]}], "out": []}, removed))
        self.assertFalse(build.RI.available({"in": [], "out": [{"o": ["minecraft:blast_furnace"]}]}, removed))

    def test_process_and_unordered_recipe(self):
        rows = []
        build.add_recipe("test:smelt", {"type": "minecraft:smelting", "ingredient": {"item": "test:ore"},
                         "result": {"id": "test:bar"}, "cookingtime": 100}, "test", rows)
        build.add_recipe("test:mix", {"type": "minecraft:crafting_shapeless", "ingredients": ["test:bar", "test:gem"],
                         "result": {"id": "test:ring"}}, "test", rows)
        build.add_recipe("test:bar", {"type": "minecraft:crafting_shapeless", "ingredients": ["test:bar"],
                         "result": {"id": "test:bar"}}, "test", rows)
        rules = {key: build.recipe_rules.IdPatterns() for key in ("metal", "refuse", "built_only")}
        rows = build.RI.thermal_routes(rows, rules, set())
        guide = StepRecipes(site_with(rows), {"step": ["test:bar", "test:ring", "test:ring"]})
        self.assertEqual(guide.section("missing"), "")
        self.assertEqual(guide.preview("missing", "none"), "")
        self.assertEqual(guide.preview("step", "step").count("<figure"), 1)
        html = guide.section("step")
        self.assertEqual(html.count("<figure"), 2)
        self.assertIn('<a class="station-link" href="process-kiln.html">Kiln</a> · 3 min 20 s', html)
        self.assertIn("Shapeless", html)
        self.assertNotIn("cgrid", html)


if __name__ == "__main__":
    unittest.main()
