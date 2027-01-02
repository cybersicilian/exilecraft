"""Keep ranged digging usable on upstream Oritech and on builds with the optional mirror."""
import json
import unittest
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "datapacks/exile-progression/data"
ADDON = "oritech:quarry_addon"
MIRROR = "oritech:laser_mirror"


def matches(test, installed):
    if test["type"] == "neoforge:mod_loaded":
        return test["modid"] in {"oritech", "create"}
    if test["type"] == "neoforge:item_exists":
        return test["item"] in installed
    if test["type"] == "neoforge:not":
        return not matches(test["value"], installed)
    raise AssertionError(test)


class QuarryRoutes(unittest.TestCase):
    def test_one_active_recipe(self):
        for root in ("oritech/recipe", "exile_core/recipe/mechanical/oritech"):
            recipes = {}
            for path in (DATA / root / "crafting/addon").glob("quarry*.json"):
                body = json.loads(path.read_text())
                self.assertEqual(body["result"], {"count": 1, "id": ADDON})
                self.assertEqual(max(map(len, body["pattern"])), 5)
                recipes[path.stem] = body
            for installed, want in [(set(), []), ({MIRROR}, []), ({ADDON}, ["quarry_optics"]),
                                    ({ADDON, MIRROR}, ["quarry"])]:
                enabled = [key for key, r in recipes.items()
                           if all(matches(c, installed) for c in r["neoforge:conditions"])]
                self.assertEqual(enabled, want, (root, installed))
            for name, r in recipes.items():
                slots = Counter(next(iter(r["key"][c].values())) for row in r["pattern"] for c in row if c != " ")
                optics = ({"c:plates/silver": 1, "exile_core:silvered_glass": 1} if name == "quarry_optics"
                          else {MIRROR: 1, "c:plates/plastic": 1})
                self.assertEqual(slots, Counter({"oritech:motor": 2, "oritech:plating": 1, "c:plates/plastic": 4,
                                                 "c:rods/steel": 2}) + Counter(optics))

    def test_gates_and_research(self):
        path = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/progression/late-tech.json"
        entries = json.loads(path.read_text())["entries"]
        row, = [r for r in entries if r["id"] == ADDON]
        self.assertEqual((row["act"], row["station"], row["skill"], row["level"]),
                         (7, "exile:engineering_bench", "engineering", 46))
        tech = json.loads((DATA / "exile/technology/act7/late_tech.json").read_text())
        self.assertEqual(tech["unlocks"].count(ADDON), 1)
        self.assertNotIn(MIRROR, tech["unlocks"])
        self.assertIn("oritech:laser_arm_block", tech["unlocks"])


if __name__ == "__main__":
    unittest.main()
