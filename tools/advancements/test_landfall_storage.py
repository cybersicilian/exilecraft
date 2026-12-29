"""Independent storage choices from the first stump to copper joinery."""
from fnmatch import fnmatchcase
import json
import unittest
from pathlib import Path

from walk import Player, load

RES = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources"
CORE = RES / "data/exile_core"
LAND = "exile_core:landfall/"
RING = "exile_frontier:tolling_ring/"
COPPER_STORES = {"chest": ["PIP", "P P", "PPP"], "barrel": ["PIP", "P P", "PIP"]}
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

    def test_copper_store_tags_cover_exactly_the_matching_recipes(self):
        skills = read(CORE / "exile/recipe_skills/pack_storage.json")
        self.assertEqual((skills["skill"], skills["level"], skills.get("hard", False)), ("construction", 5, False))
        for kind, pattern in COPPER_STORES.items():
            with self.subTest(kind=kind):
                key = RING + "wooden_" + kind
                adv = self.advs[key]
                tag = "pack_" + kind + "s"
                self.assertEqual(adv["criteria"]["c0"], {
                    "trigger": "exile_core:hint", "conditions": dict(trigger="place", match="#exile_core:" + tag, count=1)})
                variants = set(blocks(tag))
                recipes = [read(p) for p in (CORE / "recipe").glob("*_" + kind + ".json")]
                matching = {r["result"]["id"]: r for r in recipes if r.get("group") == "exile_core:" + kind}
                self.assertEqual(variants, set(matching))
                self.assertTrue(variants <= set(skills["recipes"]))
                self.assertTrue({"exile_core:oak_" + kind, "exile_core:maple_" + kind} <= variants)
                self.assertEqual(self.recipes[key], [adv["display"]["icon"]["id"]])
                self.assertIn(self.recipes[key][0], variants)
                for item, recipe in matching.items():
                    self.assertEqual(recipe["pattern"], pattern, item)
                    self.assertEqual(recipe["key"]["I"], {"tag": "c:ingots/copper"}, item)
                    wood = item.split(":")[1].removesuffix(kind)
                    crate = read(CORE / "recipe" / (wood + "crate.json"))
                    self.assertEqual(recipe["key"]["P"], crate["key"]["P"], item)

    def test_copper_stores_accept_early_placement_in_either_order(self):
        ring = next(t for t in self.tabs if t["act"] == 1)
        keys = {RING + "wooden_" + kind for kind in COPPER_STORES}
        self.assertTrue(keys <= set(ring["nodes"]))
        self.assertTrue(keys.isdisjoint(ring["required"]))
        for key in keys:
            with self.subTest(first=key):
                player = Player(self.advs, self.tabs)
                player.award_own(key)
                player.award_own(self.land["root"])
                player.settle()
                # Follow the normal route, including steps on trade tabs.
                for _ in range(len(self.land["nodes"])):
                    if player.has(ring["root"]):
                        break
                    step = player.next()
                    self.assertIsNotNone(step)
                    self.assertNotIn(step, keys)
                    player.award_own(step)
                    player.settle()
                    ready = player.has(LAND + "keep") and player.has(LAND + "copper")
                    self.assertEqual(player.has(key), ready, step)
                self.assertTrue(player.has(ring["root"]))
                self.assertEqual({k for k in keys if player.has(k)}, {key})
                player.award_own(next(iter(keys - {key})))
                player.settle()
                self.assertTrue(all(player.has(k) for k in keys))
