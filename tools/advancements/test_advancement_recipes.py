import unittest
from advancement_recipes import targets


class RecipeTargetsTest(unittest.TestCase):
    def test_item_criteria_and_route_alternatives(self):
        nodes = {
            "boss": {"criteria": [{"kind": "kill", "match": "mod:boss"}]},
            "mix": {"criteria": [{"kind": "have", "match": "mod:a|mod:b"},
                                 {"kind": "hint", "trigger": "place", "match": "mod:b"}]},
            "bench": {"criteria": [{"kind": "have", "match": "#mod:tables"}], "icon": "mod:oak_table"},
            "route": {"criteria": [{"kind": "advancement", "match": "mod:tab/mix|mod:tab/bench|mod:tab/route"}]},
            "locator": {"recipe_items": ["mod:eye"]},
            "omit": {"recipe_items": [], "criteria": [{"kind": "have", "match": "mod:a"}]},
        }
        result = targets([{"tab": "tab", "mod": "mod", "nodes": nodes}])
        self.assertNotIn("mod:tab/boss", result)
        self.assertNotIn("mod:tab/omit", result)
        self.assertEqual(result["mod:tab/route"], ["mod:a", "mod:b", "mod:oak_table"])
        self.assertEqual(result["mod:tab/locator"], ["mod:eye"])

    def test_invalid_item(self):
        with self.assertRaises(ValueError):
            targets([{"tab": "tab", "mod": "mod", "nodes": {"bad": {"recipe_items": ["#mod:tables"]}}}])


if __name__ == "__main__":
    unittest.main()
