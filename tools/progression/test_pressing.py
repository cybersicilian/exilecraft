"""Verify the press output choice without a local content index or a game launch."""
import itertools
import json
from pathlib import Path
import unittest

import pressing


QUARK = "quark:apple_crate"
FRUITS = "fruitsdelight:apple_crate"
GRID = "quark:building/crafting/compressed/apple_crate"
FLAG = {"type": "zeta:flag", "flag": "apple_crate"}
CONDITIONS = "neoforge:conditions"


def load(path):
    return json.loads(Path(path).read_text(encoding="utf-8"))


def source(block, count=9):
    return dict(block=block, input="minecraft:apple", count=count, tier="cold",
                recipe=GRID if block == QUARK else block)


class ApplePress(unittest.TestCase):
    def setUp(self):
        self.conf = load(pressing.CONF)
        self.grids = {GRID: {CONDITIONS: [FLAG]}, FRUITS: {}}
        self.live = {b: source(b) for b in (QUARK, FRUITS)}

    def generate(self):
        return pressing.press_recipes(self.live, self.grids, self.conf)

    def test_generated_recipes_match_data_and_use_the_same_flag(self):
        pair = self.generate()
        for block, recipe in pair.items():
            path = Path(pressing.OUT, block.replace(":", "/") + ".json")
            self.assertEqual(load(path), recipe)
            self.assertEqual(recipe["ingredients"], [{"item": "minecraft:apple"}] * 9)
            self.assertEqual(recipe["results"], [{"id": block}])
            self.assertNotIn("heat_requirement", recipe)
        self.assertEqual(pair[QUARK][CONDITIONS], [{"type": "neoforge:mod_loaded", "modid": "quark"}, FLAG])
        self.assertEqual(pair[FRUITS][CONDITIONS], [
            {"type": "neoforge:mod_loaded", "modid": "fruitsdelight"},
            {"type": "neoforge:not", "value": {"type": "neoforge:and", "values": pair[QUARK][CONDITIONS]}}
        ])

    def test_only_one_output_when_available(self):
        pair = self.generate()
        for quark, enabled, fruits in itertools.product((False, True), repeat=3):
            def matches(condition):
                kind = condition["type"]
                if kind == "neoforge:mod_loaded":
                    return {"quark": quark, "fruitsdelight": fruits}[condition["modid"]]
                if kind == "neoforge:and":
                    return all(map(matches, condition["values"]))
                if kind == "neoforge:not":
                    return not matches(condition["value"])
                self.assertEqual(condition, FLAG)
                return enabled

            with self.subTest(quark=quark, enabled=enabled, fruits=fruits):
                active = [b for b, r in pair.items() if all(map(matches, r[CONDITIONS]))]
                expected = [QUARK] if quark and enabled else [FRUITS] if fruits else []
                self.assertEqual(active, expected)

    def test_grid_removals_keep_both_returns(self):
        removed = load(pressing.RULE)["remove"]
        self.assertIn(GRID, removed)
        self.assertIn(FRUITS, removed)
        self.assertNotIn(GRID + "uncompress", removed)
        self.assertNotIn("fruitsdelight:apple_from_apple_crate", removed)

    def test_missing_preferred_output_does_not_suppress_fallback(self):
        del self.live[QUARK]
        self.assertEqual(self.generate()[FRUITS], pressing.press_recipe(source(FRUITS), self.conf))

    def test_no_fallback_still_respects_flag(self):
        del self.live[FRUITS]
        self.assertIn(FLAG, self.generate()[QUARK][CONDITIONS])

    def test_do_not_substitute_different_packs(self):
        for key, value in (("count", 4), ("input", "minecraft:golden_apple"), ("tier", "wet")):
            with self.subTest(key=key), self.assertRaises(ValueError):
                self.live[FRUITS] = {**source(FRUITS), key: value}
                self.generate()

    def test_missing_condition_fails_instead_of_masking_the_fallback(self):
        self.grids[GRID] = {}
        with self.assertRaises(ValueError):
            self.generate()


if __name__ == "__main__":
    unittest.main()
