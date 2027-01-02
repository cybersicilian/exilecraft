"""The Ledger may teach an ordinary craft before granting any skill benefits."""
import json
from pathlib import Path
import unittest

import gen_skills_niche as niche
from player_text import TEXT

ROOT = Path(__file__).resolve().parents[2]
TABLES = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/skills"


class ProductionMilestonesTest(unittest.TestCase):
    def test_early_practice_and_later_benefits(self):
        self.assertEqual(niche.unlocks("1 Set gems. Use a vise. 20 Read cuts. 99 Keep extra dust.", "Test"), [
            {"level": 1, "text": "Set gems. Use a vise"},
            {"level": 20, "text": "Read cuts"},
            {"level": 99, "text": "Keep extra dust"},
        ])
        for text in ("", "No level", "1 Start. 1 Again", "45 Start. 20 Earlier", "0 Start", "20 Start. 100 End"):
            with self.subTest(text=text), self.assertRaises(SystemExit):
                niche.unlocks(text, "Test")

    def test_authoring_and_ledger_agree(self):
        skills = {"arson", "plundering", "dyeing", "forgery"}
        for path in niche.DOCS:
            for name, body in niche.sections(path.read_text(encoding="utf-8")):
                if niche.snake(name) not in skills:
                    continue
                skill, data = niche.skill_doc(name, body)
                written = json.loads((TABLES / f"{skill}.json").read_text(encoding="utf-8"))
                authored = niche.guided(niche.relevel(niche.ranked(niche.apply(data))))
                self.assertEqual(authored["unlocks"], written["unlocks"], skill)
                self.assertEqual(authored["branches"], written["branches"], skill)
                if skill != "forgery":
                    self.assertEqual(1, authored["unlocks"][0]["level"], skill)
                skills.remove(skill)
        self.assertFalse(skills)

    def test_station_grid_is_not_a_milestone(self):
        for path in TABLES.glob("*.json"):
            skill = json.loads(path.read_text(encoding="utf-8"))
            rows = [row["text"] for row in skill.get("unlocks", [])]
            rows.extend(TEXT["unlocks"].get(skill["skill"], {}).values())
            for text in rows:
                self.assertNotRegex(text.lower(), r"ring [4-6] of the station grid", path.name)


if __name__ == "__main__":
    unittest.main()
