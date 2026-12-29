"""First shelter must be reachable without spending a bead or taking the leather route."""
import json
import unittest
from pathlib import Path

from walk import Player, load

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "mods/exile-core/src/main/resources/data/exile_core"
LAND = "exile_core:landfall/"


class ShelterTest(unittest.TestCase):
    def test_each_piece_counts_independently_then_home(self):
        advs, tabs = load()
        for first, second in (("wattle", "pallet"), ("pallet", "wattle")):
            p = Player(advs, tabs)
            for node in ("root", "awake", "hands", "edge", "stump", "pegs", "frame", "weave", "rack", first, "roof"):
                p.award_own(LAND + node)
            p.settle()
            self.assertTrue(p.has(LAND + first))
            self.assertFalse(p.has(LAND + "roof"))
            rid = LAND + second
            for step in ("craft", "place"):
                for key, c in advs[rid]["criteria"].items():
                    if c["conditions"].get("trigger") == step:
                        p.done[rid].add(key)
                p.settle()
                self.assertEqual(p.has(LAND + "roof"), step == "place")
            self.assertFalse(p.has(LAND + "inlay"))

    def test_fresh_grid_and_unlocked_rack(self):
        locks = json.loads((DATA / "exile/step_locks/core_route.json").read_text())["locks"]
        self.assertFalse(any("drying_rack" in item for lock in locks for item in lock["items"]))
        self.assertIn("meadow:straw_bed", json.loads((DATA / "exile/recipe_rules/shelter.json").read_text())["remove"])
        for part in ("wooden_frame", "woven_panel", "rope_hinge", "straw_mattress", "straw_bed", "wattle_door"):
            recipe = json.loads((DATA / f"recipe/shelter/{part}.json").read_text())
            self.assertLessEqual(len(recipe["pattern"]), 2)
            self.assertTrue(all(len(row) <= 2 for row in recipe["pattern"]))
            self.assertTrue(recipe["result"]["id"].endswith(":" + part))
