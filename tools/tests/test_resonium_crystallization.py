"""Pack-level checks for both Resonium Dust supply routes (#3761)."""
import json
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "datapacks/exile-progression/data"
CORE = ROOT / "mods/exile-core/src/main/resources/data"
sys.path.insert(0, str(ROOT / "tools/progression"))
import curve_graph
import recipe_rules


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


class ResoniumCrystallization(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.rules = recipe_rules.load()

    def recipe(self, path):
        data = read(DATA / path)
        self.assertFalse(self.rules.removes(recipe_rules.recipe_id(DATA / path, DATA), data))
        return data

    def test_powered_chiller_takes_only_the_mixer_fluid(self):
        chill = self.recipe("oritech/recipe/cooler/resonium_dust.json")
        self.assertEqual(chill["type"], "oritech:cooler")
        self.assertEqual(curve_graph.station_of(chill["type"]), (["oritech:cooler_block"], True))
        self.assertEqual(curve_graph.needs_of(chill), ["fluid:create_enchantment_industry:experience"])
        self.assertEqual(curve_graph.results(chill), ["exile_core:resonium_dust"])
        self.assertEqual(chill["ingredients"], [])
        self.assertEqual(chill["time"], 200)
        self.assertEqual(chill["results"], [{"id": "exile_core:resonium_dust", "count": 1}])
        self.assertCountEqual(chill["neoforge:conditions"], [
            {"type": "neoforge:mod_loaded", "modid": mod}
            for mod in ("oritech", "create_enchantment_industry", "exile_core")
        ])
        berries = self.recipe("create_enchantment_industry/recipe/mixing/liquid_resonance_from_berries.json")
        fluid = berries["results"][0]
        self.assertIn(fluid["id"], read(DATA / "c/tags/fluid/experience.json")["values"])
        self.assertEqual(chill["fluidInput"], {"fluid": fluid["id"], "amount": 250})
        self.assertEqual(5 * fluid["amount"], chill["fluidInput"]["amount"])

    def test_machine_gates_the_new_route(self):
        progression = CORE / "exile_core/exile/progression"
        machines = {r["id"]: r for r in read(progression / "late-tech.json")["entries"]}
        chiller = machines["oritech:cooler_block"]
        self.assertEqual((chiller["act"], chiller["change"], chiller["skill"], chiller["level"]),
                         (7, "gate", "engineering", 46))
        tech = read(DATA / "exile/technology/act7/late_tech.json")
        self.assertIn(chiller["id"], tech["unlocks"])
        materials = {r["id"]: r for r in read(progression / "materials.json")["entries"]}
        self.assertLess(materials["exile_core:resonium_dust"]["act"], 7)

    def test_milling_still_produces_the_same_dust(self):
        mill = self.recipe("create/recipe/milling/starglass_shard.json")
        self.assertEqual(mill["ingredients"], [{"tag": "c:gems/starglass"}])
        self.assertEqual(mill["results"], [{"id": "exile_core:resonium_dust"},
                                           {"id": "exile_core:resonium_dust", "chance": 0.25}])


if __name__ == "__main__":
    unittest.main()
