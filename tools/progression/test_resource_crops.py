"""Keep resource crops, their raw grist and the soft crafting keys in step."""
import csv
import json
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DOC = ROOT / "docs/progression"
DATA = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile"
MA = "mysticalagriculture:"
ADD = "mysticalagradditions:"


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


class ResourceCrops(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        with (DOC / "ledger/nature.csv").open(encoding="utf-8", newline="") as source:
            cls.live = {r["item"]: r for r in csv.DictReader(source)
                        if r["change"] not in {"cut", "hide", "merge"}}
        cls.entries = {e["id"]: e for e in read(DATA / "progression/nature.json")["entries"]}
        cls.moves = {m["id"]: m for m in read(DOC / "pacing.json")["moves"]}

    def check_item(self, item, act, level):
        row = self.live[item]
        self.assertEqual((str(act), "farming", str(level)), (row["act"], row["skill"], row["level"]), item)
        entry = self.entries[item]
        self.assertEqual((act, "farming", level), (entry["act"], entry["skill"], entry["level"]), item)

    def test_live_crop_sets(self):
        for item, row in self.live.items():
            if not (item.startswith(MA) and item.endswith("_crop") and row["kind"] == "block"):
                continue
            with self.subTest(crop=item):
                base = item.removesuffix("_crop")
                seed = self.live[base + "_seeds"]
                for suffix in ("_seeds", "_crop", "_essence"):
                    self.check_item(base + suffix, int(seed["act"]), int(seed["level"]))

    def test_late_grades(self):
        expected = {5: ("pure-grist", 9, 65), 6: ("insanium", 10, 75)}
        grades = {MA + c["name"]: c["tier"] for c in read(DATA / "mystical_crops.json")["crops"]
                  if c["tier"] in expected}
        for item, row in self.live.items():
            if item.startswith(MA) and item.endswith("_seeds") and "pure grist" in row["gate"]:
                grades.setdefault(item.removesuffix("_seeds"), 5)
        for boss in ("nether_star", "dragon_egg", "gaia_spirit"):
            grades[MA + boss] = 6
        self.assertEqual(5, grades[MA + "diamond"])
        for base, grade in grades.items():
            move, act, level = expected[grade]
            self.assertEqual(act, self.moves[move]["to"])
            for suffix in ("_seeds", "_crop", "_essence"):
                with self.subTest(item=base + suffix):
                    self.check_item(base + suffix, act, level)

    def test_soft_keys(self):
        paxel = ADD + "paxel/supremium"
        self.check_item(ADD + "supremium_paxel", 9, 65)
        for move, grist, act, level in (("pure-grist", MA + "supremium_essence", 9, 65),
                                        ("insanium", ADD + "insanium_essence", 10, 75)):
            self.check_item(grist, act, level)
            keys = read(DATA / "recipe_skills/pacing" / (move + ".json"))
            self.assertEqual(("farming", level), (keys["skill"], keys["level"]))
            self.assertIn(grist, keys["recipes"])
            self.assertEqual(move == "pure-grist", paxel in keys["recipes"])


if __name__ == "__main__":
    unittest.main()
