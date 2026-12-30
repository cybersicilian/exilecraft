"""Check the dynamic translation keys against the actual species table and favour routes."""
import json
import re
import unittest
from pathlib import Path

MODS = Path(__file__).resolve().parents[2] / "mods"
LEGENDS = MODS / "exile-legends/src/main"
TALK = LEGENDS / "java/com/cybersicilian/exile_legends/talk"
SPECIES = MODS / "exile-core/src/main/resources/data/exile_core/exile/characters/species.json"
LANG = LEGENDS / "resources/assets/exile_favours/lang/en_us.json"
PREFIX = "exile_legends.favours."


def unique(pairs):
    result = dict(pairs)
    if len(result) != len(pairs):
        raise ValueError("Duplicate translation key")
    return result


class TestFavours(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        raw = json.loads(LANG.read_text(), object_pairs_hook=unique)
        cls.lines = {key.removeprefix(PREFIX): line for key, line in raw.items()}
        cls.book = (TALK / "FavourBook.java").read_text()

    def test_every_species_has_a_distinct_exchange(self):
        ids = {s["id"] for s in json.loads(SPECIES.read_text())["species"]} | {"local"}
        self.assertEqual(ids, {k.split(".")[1] for k in self.lines if k.startswith("kin.")})
        for part in ("story", "ask", "reply", "guest"):
            values = [self.lines[f"kin.{key}.{part}"] for key in ids]
            self.assertEqual(len(values), len(set(values)), part)
            if part == "ask":
                self.assertTrue(all(s.endswith("?") and len(s) <= 42 for s in values))

    def test_routes_and_tracker(self):
        jobs = re.findall(r"^ +([A-Z]+)\(\d+, \d+, (Step\.[^)]+)\)", self.book, re.M)
        self.assertGreaterEqual(len(jobs), 14)
        used = {"return"}
        for name, route in jobs:
            job = name.lower()
            for part in ("title", "offer", "end", "memory"):
                self.assertIn(f"{job}.{part}", self.lines)
            for step in re.findall(r"Step\.([A-Z]+)", route.lower(), re.I):
                used.add(step)
                if step in {"seat", "neighbour"}:
                    self.assertIn(f"{job}.ask.{step}", self.lines)
                    if job not in {"chalk", "table"}:
                        self.assertIn(f"{job}.{step}", self.lines)
        for part in ("track", "goal"):
            self.assertEqual(used, {k.split(".")[1] for k in self.lines if k.startswith(part + ".")})

    def test_favour_amounts_do_not_repeat_the_currency(self):
        for key in ("terms", "pay", "thanks"):
            with self.subTest(key=key):
                self.assertRegex(self.lines[key], r"%(?:1\$)?s")
                self.assertNotRegex(self.lines[key], r"(?i)\b(?:coppers?|coins?|garnets?|beads?)\b")
        self.assertIn("%6$s", self.lines["thanks"])
        self.assertIn("beads", self.lines["wage"].lower())

    def test_menus_and_format_arguments(self):
        for filename in ("FavourTalk", "FavourLore", "FavourTrail"):
            source = (TALK / (filename + ".java")).read_text()
            for key in re.findall(r'text\("([a-z._]+)"', source):
                if not key.endswith("."):
                    self.assertIn(key, self.lines)
        for key in ("capital", "charter", "small", "busy"):
            self.assertIn("place." + key, self.lines)
        for key in ("storm", "rain", "night", "landfall", "day"):
            self.assertIn("weather." + key, self.lines)
        for key, value in self.lines.items():
            self.assertTrue(value.strip(), key)
            self.assertNotIn("%", re.sub(r"%(?:[1-6]\$)?s", "", value), key)
            if key.startswith("kin."):
                self.assertNotIn("%", value, key)
            if key.startswith(("track.", "goal.")):
                limit = 2 if key.startswith("track.") else 3
                self.assertTrue(all(int(n) <= limit for n in re.findall(r"%(\d+)\$", value)), key)


if __name__ == "__main__":
    unittest.main()
