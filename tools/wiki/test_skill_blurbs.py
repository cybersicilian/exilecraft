"""Run with python3 -B tools/wiki/test_skill_blurbs.py. Exercise the real skill page generator."""
import json
import unittest
from unittest.mock import patch

import build


class SkillBlurbs(unittest.TestCase):
    def test_all_skill_pages(self):
        prefix = "exile_core.skill_blurb."
        roots = build.all_roots()
        with patch.object(build, "W", build.Wiki()), patch.object(build, "ALL_ROOTS", roots):
            for _, root in roots:
                for lang in (root / "assets").glob("*/lang/en_us.json"):
                    build.W.lang.update(json.loads(lang.read_text()))
            tables = {j["skill"]: j for d in build.exile_dirs("skills") for f in d.glob("*.json")
                      for j in [json.loads(f.read_text())]}
            blurbs = {k.removeprefix(prefix): v for k, v in build.W.lang.items() if k.startswith(prefix)}
            self.assertIn("mining", tables)
            self.assertEqual(blurbs.keys(), tables.keys())
            build.W.link_tag = build.link_tag
            build.read_skills()
            for skill, data in tables.items():
                with self.subTest(skill=skill):
                    text = blurbs[skill]
                    self.assertRegex(text, r"^[A-Z].+\. [A-Z].+\.$")
                    self.assertNotRegex(text, r"#\d|_|\.json|[%{}]")
                    self.assertLessEqual(len(text), 200)
                    page = build.W.pages["skill:" + skill]
                    self.assertEqual(page["d"], f"<p>{build.esc(text)}</p>")
                    bonuses = data["bonuses"]
                    self.assertEqual("inactive" in text, any("pending" in b for b in bonuses))
                    figures = dict(page["sec"]).get("Flat bonuses", "")
                    for bonus in bonuses:
                        self.assertEqual(build.esc(bonus["text"]) in figures, "pending" not in bonus)
                    if data.get("groups"):
                        self.assertIn("average", text)
                        self.assertIn("average", dict(page["sec"])["Skills under it"])
                    if not data.get("character_level", True):
                        self.assertEqual(page["sub"], "Bonus skill")

    def test_counts_and_shares(self):
        self.assertEqual(build.skill_amount(0.5), "50%")
        self.assertEqual(build.skill_amount(1), "100%")
        self.assertEqual(build.skill_amount(2), "+2")
        self.assertEqual(build.skill_amount(30), "+30")


if __name__ == "__main__":
    unittest.main()
