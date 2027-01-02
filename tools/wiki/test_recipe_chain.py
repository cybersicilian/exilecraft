"""Check graph data against game slot semantics and wiki navigation."""
import subprocess
import sys
import unittest
from types import SimpleNamespace
from urllib.parse import parse_qs, urlparse

import build
from recipe_chain import RecipeIndex, chance, href, link
import recipe_inputs
import recipe_materials


class CraftingChainTests(unittest.TestCase):
    def test_standalone_recipe_imports(self):
        # CLI execution starts without an imported wiki "build" in sys.modules.
        # world needs the progression builder, even when the encyclopedia is on the path.
        probe = """
import runpy
from pathlib import Path
runpy.run_path("tools/wiki/build.py")
import world
assert Path(world.build.__file__).resolve() == Path("tools/progression/build.py").resolve()
assert "result" in world.OUT_KEYS and "ingredients" in world.IN_KEYS
"""
        subprocess.run([sys.executable, "-IB", "-c", probe], cwd=build.ROOT, check=True)

    def test_server_heat_routes_use_selected_ingredients(self):
        import server_registry
        rid = "exile_core:thermal/demo/ore"
        registry = {"absent": ["demo:removed"], "heat": [
            [rid, "exile_core:firing", "demo:ore", "demo:ingot", 2, "Blast Furnace Hearth", 200],
            [rid, "exile_core:firing", "demo:cut", "demo:ingot", 2, "Blast Furnace Hearth", 200],
        ]}
        rows = [{"id": "demo:stale", "ty": "minecraft:blasting"},
                {"id": "demo:removed", "ty": "minecraft:crafting_shaped"}]
        row, = server_registry.project(rows, registry, {"demo:cut"})
        self.assertEqual(row["id"], rid)
        self.assertEqual(row["in"], [{"o": ["demo:ore"]}])
        self.assertEqual(row["out"], [{"o": ["demo:ingot"], "n": 2}])
        self.assertEqual(row["st"], "Blast Furnace Hearth")

    def test_tag_operations_and_optional_references(self):
        tag = {"other:removed"}
        recipe_inputs.merge_tag(tag, {"replace": True, "values": [
            "iron_ingot", "#common:other", {"id": "absent:missing", "required": False},
            {"id": "#optional:group", "required": False}, "supply:discard"], "remove": ["supply:discard"]},
            lambda key: False)
        self.assertEqual(tag, {"minecraft:iron_ingot", "#common:other", "#optional:group"})

    def test_union_intersection_and_exclusions(self):
        first = {"o": ["demo:a", "demo:b"], "tag": "demo:wood"}
        second = {"o": ["demo:b", "demo:c"], "tag": "demo:dry"}
        either = recipe_materials.alternatives([first, second, {"o": ["demo:d"]}])
        self.assertEqual(either["o"], ["demo:a", "demo:b", "demo:c", "demo:d"])
        self.assertEqual(either["direct"], ["demo:d"])
        both = recipe_materials.alternatives([first, second], intersect=True)
        self.assertEqual(both["o"], ["demo:b"])
        self.assertTrue(both["all"])
        self.assertEqual(both["tags"], ["demo:wood", "demo:dry"])

    def test_full_tag_is_distinct_from_recipe_choices(self):
        members = [f"demo:wood_{i}" for i in range(150)]
        entry = {"tag": "demo:wood", "o": members[:4]}
        site = SimpleNamespace(
            w={"tags": {"demo:wood": members}, "recipes": []}, by_slug={"material": {}},
            icon=lambda sp: sp, info=lambda k: {"t": k, "s": "material", "sp": k + ".png"})
        book = RecipeIndex(site)
        i, n, keep = book.input(entry)
        self.assertEqual((n, keep), (1, 0))
        allowed, tags, _ = book.slots[i]
        self.assertEqual(len(allowed), 4)
        self.assertEqual(len(book.tags[tags[0]][1]), 150)
        self.assertEqual(len(book.item_ids), 150)
        self.assertEqual(len({it[3] for it in book.items}), 1)
        self.assertEqual(book.input(entry), (i, 1, 0))

    def test_numeric_assembly_weights(self):
        example = {"ty": "create:sequenced_assembly", "out": [{"ch": 120}, {"ch": 8}, {}]}
        self.assertAlmostEqual(chance(example, example["out"][0]), 120 / 129)
        self.assertEqual(chance({"ty": "create:crushing"}, {"ch": .75}), .75)
        self.assertEqual(chance({"ty": "minecraft:crafting_shaped"}, {}), 1)

    def test_recursive_intermediates_and_secondary_fluids(self):
        seeds = [{"in": [{"fl": "mod:a", "fo": ["mod:a", "mod:b"]}]}]
        candidates = [
            {"out": [{"fl": "mod:b"}], "in": [{"o": ["mod:part"]}]},
            {"out": [{"o": ["mod:part"]}], "in": [{"fl": "mod:b"}]},
            {"out": [{"o": ["mod:unrelated"]}], "in": [{"fl": "mod:a"}]},
        ]
        self.assertEqual(recipe_inputs.dependencies_of(seeds, candidates), candidates[:2])

    def test_tool_definition_and_wood_cost(self):
        parts = ["tconstruct:small_blade", "tconstruct:tool_handle"]
        definition = {"modules": [{"type": "tconstruct:part_stats", "parts": parts}]}
        rows = {
            "assembly": {"type": "tconstruct:tool_building", "result": "exile_tinkers:saw"},
            "tconstruct:tools/materials/wood/planks/default": {
                "value": 1, "needed": 1, "material": "tconstruct:wood", "ingredient": {"tag": "minecraft:planks"}},
            "blade": {"type": "tconstruct:part_builder", "pattern": parts[0], "cost": 2,
                      "pattern_item": [{"tag": "tconstruct:patterns/default"}]},
        }
        recipe_materials.tool_bills(rows, {"exile_tinkers:saw": recipe_materials.tool_parts(definition)})
        self.assertEqual(rows["assembly"]["ingredients"], parts)
        self.assertEqual(rows["blade"]["ingredients"][1]["count"], 2)

    def test_consumed_and_reusable_casts(self):
        row = {"type": "tconstruct:casting_table", "cast": {"item": "demo:cast"},
               "fluid": {"tag": "c:molten_copper", "amount": 90}}
        inputs = list(recipe_materials.extra_inputs(row, build.slot_from, lambda *_: ["mod:metal"]))
        self.assertEqual(inputs[0], {"fl": "mod:metal", "fo": ["mod:metal"], "ft": "c:molten_copper", "n": 90})
        self.assertTrue(inputs[1]["tool"])
        row["cast_consumed"] = True
        self.assertNotIn("tool", list(recipe_materials.extra_inputs(row, build.slot_from, lambda *_: []))[1])

    def test_fluids_keep_ledger_ids_and_amounts(self):
        slot = build.slot_from({"id": "exile_core:beer_barley", "amount": 1000})
        self.assertEqual(slot["o"], ["exile_core:beer_barley"])
        self.assertEqual(slot["fl"], "exile_core:beer_barley")
        self.assertEqual(slot["n"], 1000)
        base = {"ingredient": {"tag": "#c:water"}, "amount": 250}
        fluid = recipe_materials.fluid_slot(base, lambda *_: ["minecraft:water"])
        self.assertEqual((fluid["ft"], fluid["n"]), ("c:water", 250))

    def test_fluid_without_a_separate_article_stays_selectable(self):
        from unittest.mock import patch
        book = build.Wiki()
        tea = "create:tea"
        recipe = {"id": "create:mixing/tea", "out": [build.slot_from({"id": tea, "amount": 500})],
                  "in": [{"fl": "minecraft:water", "n": 250}]}
        book.recipes.append(recipe)
        book.pages[tea] = {"k": "item", "id": tea}
        with patch.object(build, "W", book), patch.object(build, "HAVE_LEDGER", True), patch.object(build, "REMOVED", []):
            build.drop_removed()
        self.assertNotIn(tea, book.pages)
        self.assertEqual(recipe_inputs.dependencies_of([], book.intermediates), [recipe])

    def test_mould_fluid_is_part_of_the_route(self):
        from recipe_chain import keys
        def filled(metal):
            return build.slot_from({"id": "exile_tinkers:filled_ingot_mold",
                                    "components": {"exile_tinkers:mold_fluid": "demo:" + metal}})
        self.assertNotEqual(keys(filled("iron")), keys(filled("copper")))
        self.assertEqual(keys(filled("iron")), keys(filled("iron"), output=True))

    def test_inscriber_print_keeps_its_press(self):
        from unittest.mock import patch
        example = {"type": "ae2:inscriber", "ingredients": {
            "top": {"item": "demo:press"}, "middle": {"item": "demo:silicon"}},
            "mode": "inscribe", "result": {"id": "demo:printed_silicon"}}
        with patch.object(build, "loaded_mods", return_value={"ae2"}):
            out = []
            build.add_recipe("demo:print", example, "ae2", out)
            self.assertTrue(out[0]["in"][0]["tool"])
            self.assertNotIn("tool", out[0]["in"][1])
            example["mode"] = "press"
            build.add_recipe("demo:finish", example, "ae2", out)
            self.assertFalse(any(s.get("tool") for s in out[-1]["in"]))

    def test_specific_grid_and_specific_output(self):
        recipe = {"id": "mod:one/second"}
        item = "other:variant"
        route = urlparse(href(recipe, item))
        self.assertEqual(route.path, "recipe-chain.html")
        self.assertEqual(parse_qs(route.query), {"recipe": [recipe["id"]], "item": [item]})
        self.assertIn("&amp;item=other:variant", link(recipe, item))


if __name__ == "__main__":
    unittest.main()
