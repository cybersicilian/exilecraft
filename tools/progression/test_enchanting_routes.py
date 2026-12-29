"""The two Blaze upgrades must be obtainable without vanilla enchanting or smithing."""
import json
import unittest
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "datapacks/exile-progression/data"
CEI = "create_enchantment_industry"
RECIPES = DATA / CEI / "recipe"
PROGRESSION = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/progression"


def read(path):
    return json.loads(path.read_text())


class EnchantingRoutes(unittest.TestCase):
    def test_bench_inputs_and_gates(self):
        ledger = {r[1]: r for r in read(ROOT / "docs/progression/map/ledger.json")}
        gates = {r["id"]: r for r in read(PROGRESSION / "magic.json")["entries"]}
        for machine, act, level, bench, tech, cap, side in (
            ("blaze_enchanter", 4, 22, "workbench", "magic", "minecraft:bookshelf", "minecraft:lapis_block"),
            ("blaze_forger", 5, 30, "engineering_bench", "workshop", "create:mechanical_press", "minecraft:iron_block"),
        ):
            item = f"{CEI}:{machine}"
            recipe = read(RECIPES / "smithing" / f"{machine}.json")
            self.assertEqual(recipe["type"], "minecraft:crafting_shaped")
            self.assertEqual(recipe["result"], {"id": item, "count": 1})
            self.assertEqual({c["modid"] for c in recipe["neoforge:conditions"]}, {"create", CEI})
            actual = Counter(recipe["key"][k]["item"] for row in recipe["pattern"] for k in row if k != " ")
            self.assertEqual(actual, {cap: 1, side: 2, "create:blaze_burner": 1, f"{CEI}:enchanting_template": 1})
            for ingredient in actual:
                self.assertIn(ledger[ingredient][6], ("keep", "recipe"))
                self.assertLessEqual(ledger[ingredient][4], act)
            gate = gates[item]
            self.assertEqual((gate["act"], gate["level"], gate["skill"], gate["station"]),
                             (act, level, "engineering", f"exile:{bench}"))
            self.assertIn(item, read(DATA / f"exile/technology/act{act}/{tech}.json")["unlocks"])

    def test_blank_and_liquid(self):
        fluid = CEI + ":experience"
        blank = read(RECIPES / "filling/enchanting_template.json")
        self.assertEqual(blank["results"], [{"id": CEI + ":enchanting_template"}])
        self.assertEqual(blank["ingredients"][0], {"tag": "c:plates/brass"})
        self.assertEqual(blank["ingredients"][1]["fluid"], fluid)
        self.assertEqual(blank["ingredients"][1]["amount"], 250)
        for suffix, amount in [("", 100), ("_from_berries", 50)]:
            recipe = read(RECIPES / f"mixing/liquid_resonance{suffix}.json")
            self.assertEqual(recipe["heat_requirement"], "heated")
            self.assertEqual(recipe["results"], [{"id": fluid, "amount": amount}])
            if suffix:
                self.assertEqual(recipe["ingredients"], [{"item": "ars_nouveau:sourceberry_bush"}] * 4)
            else:
                self.assertEqual(recipe["ingredients"][:2], [{"tag": "c:gems/amethyst"}, {"tag": "c:gems/lapis"}])
                self.assertEqual(recipe["ingredients"][2]["amount"], 250)
                self.assertEqual(recipe["ingredients"][2]["fluid"], "minecraft:water")


if __name__ == "__main__":
    unittest.main()
