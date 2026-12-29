"""The initial 2×2 stump supports independent loose-item stores before the first fire."""
from fnmatch import fnmatchcase
import json
import unittest
from pathlib import Path

from walk import Player, load

RES = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources"
CORE = RES / "data/exile_core"
LAND = "exile_core:landfall/"
STORES = {
    "basket": ("exile_core:basket", "basket", ["SC", "CS"]),
    "wooden_crate": ("#exile_core:wooden_crates", "oak_crate", ["PP", "PC"]),
    "hide_sack": ("exile_core:hide_sack", "hide_sack", ["HC", "HH"]),
}


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def blocks(tag):
    for value in read(CORE / "tags/block" / (tag + ".json"))["values"]:
        if value.startswith("#exile_core:"):
            yield from blocks(value.split(":")[1])
        else:
            yield value


class FirstStorage(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.advs, cls.tabs = load()
        cls.land = next(t for t in cls.tabs if t["act"] == 0)
        cls.recipes = read(RES / "assets/exile_core/progress/recipes.json")

    def test_stump_recipes_and_placement(self):
        for name, (match, item, pattern) in STORES.items():
            with self.subTest(name=name):
                key = LAND + name
                adv = self.advs[key]
                self.assertIn(key, self.land["nodes"])
                self.assertNotIn(key, self.land["required"])
                self.assertEqual(adv["parent"], LAND + "stump")
                self.assertEqual(adv["criteria"]["c0"], {
                    "trigger": "exile_core:hint", "conditions": dict(trigger="place", match=match, count=1)})
                recipe = read(CORE / "recipe" / (item + ".json"))
                self.assertEqual(recipe["pattern"], pattern)
                self.assertEqual(recipe["key"]["C"], {"tag": "exile_core:cordage"})
                output = recipe["result"]["id"]
                self.assertEqual(self.recipes[key], [output])
                self.assertIn(output, self.recipes[LAND + "route_keep"])

    def test_all_and_only_wooden_crates(self):
        recipes = [read(p) for p in (CORE / "recipe").glob("*_crate.json")]
        wooden = {r["result"]["id"] for r in recipes if r.get("group") == "exile_core:crate"}
        self.assertTrue({"exile_core:oak_crate", "exile_core:pear_crate", "exile_core:maple_crate"} <= wooden)
        self.assertEqual(set(blocks("wooden_crates")), wooden)

    def test_one_store_and_a_yard_count_before_fire_without_skipping_night(self):
        for name in STORES:
            with self.subTest(name=name):
                player = Player(self.advs, self.tabs)
                for step in ("root", "awake", "hands", "edge", "stump"):
                    player.award_own(LAND + step)
                player.settle()
                self.assertFalse(player.has(LAND + name))
                player.award_own(LAND + name)
                keep = self.advs[LAND + "keep"]["criteria"]
                self.assertEqual(keep["c1"]["conditions"]["trigger"], "place")
                self.assertEqual(keep["c0"]["conditions"]["trigger"], "stockpile")
                patterns = keep["c1"]["conditions"]["match"].split("|")
                if any(fnmatchcase(self.recipes[LAND + name][0], p) for p in patterns):
                    player.done[LAND + "keep"].add("c1")
                player.settle()
                self.assertEqual({n for n in STORES if player.has(LAND + n)}, {name})
                self.assertFalse(player.has(LAND + "keep"))
                player.done[LAND + "keep"].add("c0")
                player.settle()
                self.assertTrue(player.has(LAND + "keep"))
                self.assertFalse(player.has(LAND + "route_keep"))
                for step in ("twist", "hafted", "fire"):
                    player.award_own(LAND + step)
                player.settle()
                self.assertTrue(player.has(LAND + "route_fire"))
                self.assertFalse(player.has(LAND + "route_keep"))
                player.award_own(LAND + "first_night")
                player.settle()
                self.assertTrue(player.has(LAND + "route_keep"))
