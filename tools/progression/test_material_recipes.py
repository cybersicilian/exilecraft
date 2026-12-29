"""Local ingredient restrictions must survive the pack's recipe rules and role rewrites."""
import json
from pathlib import Path
import unittest

import ingredient_rewrite
import recipe_rules
import world


DATA = Path(recipe_rules.DP)
DUST = {"item": "botania:pixie_dust"}
VILLAGE = "iceandfire:pixie_dust"
AMBERWAX = "exile_frontier:amberwax"
WAXES = {"minecraft:honeycomb", "complicated_bees:beeswax", "immersive_weathering:tallow", "species:wicked_wax"}


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def members(path):
    return {v if isinstance(v, str) else v["id"] for v in read(path)["values"]}


class MaterialRecipes(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.rules = recipe_rules.load()
        tags = {"c:wax": members(DATA / "c/tags/item/wax.json"), "c:dusts/pixie": {DUST["item"], VILLAGE}}
        items = set().union(*tags.values(), ingredient_rewrite.load_swaps())
        cls.rewrite = ingredient_rewrite.Rewriter(items, lambda tag: tags.get(tag, set()), world.OUT_KEYS, world.IN_KEYS)

    def recipe(self, rid):
        namespace, path = rid.split(":")
        raw = read(DATA / namespace / "recipe" / (path + ".json"))
        self.assertFalse(recipe_rules.is_removal(raw) or self.rules.removes(rid, raw), rid)
        return self.rewrite.recipe(rid, raw)[0]

    def test_only_plain_candle_excludes_amberwax(self):
        shared = members(DATA / "c/tags/item/wax.json")
        self.assertTrue(WAXES | {AMBERWAX} <= shared)
        self.assertIn("#c:wax", members(DATA / "exile_core/tags/item/waterproofing.json"))
        candle = self.recipe("minecraft:candle")
        self.assertEqual(candle["pattern"], ["S", "H"])
        self.assertEqual(read(DATA / "minecraft/recipe/candle.json")["key"]["S"], {"tag": "c:strings"})
        self.assertEqual(candle["key"]["S"], {"tag": "exile_core:cordage"})
        self.assertEqual(candle["key"]["H"], {"type": "neoforge:difference", "base": {"tag": "c:wax"},
                                              "subtracted": {"item": AMBERWAX}})
        self.assertEqual(candle["result"], {"id": "minecraft:candle", "count": 1})

    def test_botania_consumers_require_apparatus_dust(self):
        for path in ("bifrost", "conjuration_catalyst", "gaia_pylon", "spectral_platform", "starfield_creator",
                     "warp_lens", "petal_apothecary/loonium", "petal_apothecary/orechid",
                     "petal_apothecary/orechid_ignem"):
            with self.subTest(recipe=path):
                recipe = self.recipe("botania:" + path)
                slots = list(recipe["key"].values()) if "key" in recipe else recipe["ingredients"]
                self.assertEqual(slots.count(DUST), 1)
                self.assertNotIn("c:dusts/pixie", str(slots))
                self.assertNotIn(VILLAGE, str(slots))
                output = recipe.get("result") or recipe["output"]
                self.assertEqual(output["id"], "botania:" + path.split("/")[-1])
                self.assertEqual(output["count"], 2 if path == "spectral_platform" else 1)
                if path.startswith("petal_apothecary/"):
                    self.assertIn({"tag": "c:ingots/platinum"}, slots)

    def test_both_dust_sources_remain(self):
        tag = DATA.parents[1] / "exile-tags/data/c/tags/item/dusts/pixie.json"
        self.assertFalse(read(tag).get("replace", False))
        self.assertIn(VILLAGE, members(tag))
        village = read(DATA / "iceandfire/loot_table/chest/village_scribe.json")
        self.assertIn(VILLAGE, str(village))
        apparatus = self.recipe("botania:apparatus/pixie_dust")
        self.assertEqual(apparatus["result"], {"id": DUST["item"], "count": 1})
        self.assertEqual(apparatus["sourceCost"], 50)
        self.assertEqual(apparatus["reagent"], {"tag": "c:gems/mana_pearl"})
        self.assertEqual(apparatus["pedestalItems"], [{"tag": "c:nuggets/terrasteel"}])


if __name__ == "__main__":
    unittest.main()
