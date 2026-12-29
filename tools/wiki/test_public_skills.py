"""Check every published skill against the game's own level and branch tables."""
import html
import re
import unittest
from unittest.mock import patch

import build
import layout
from player_sources import english
from player_tables import read
from player_skills import total_xp
from views import Site, slugify


class SkillPages(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        wiki = build.Wiki()
        wiki.lang.update(english())
        wiki.link_tag = build.link_tag
        wiki.page("example", t="Construction", k="item")
        with patch.object(build, "W", wiki), patch.object(build, "ALL_ROOTS", build.all_roots()), \
                patch.object(build, "TITLE_MAP", {}):
            cls.skills = {s["skill"]: s for d in build.exile_dirs("skills")
                          for path in d.glob("*.json") for s in [read(path)]}
            build.read_skills()
            build.player_build()
            build.finalize(None, False, False)
            data = build.export()
            data["guides"] = build.guides(None, False)
        data["meta"] = {"reference": False}
        cls.site = Site(data, lambda _: None)

    def test_xp_curve(self):
        self.assertEqual([total_xp(i) for i in (1, 5, 65, 99)], [0, 388, 449_428, 13_034_431])

    def test_all_skill_routes(self):
        site = self.site
        expected = {"skill-" + slugify(s) for s in self.skills}
        self.assertIn("skill-construction", expected)
        self.assertEqual(expected, {p["s"] for p in site.cats["Skills"]})
        self.assertFalse(any(p["k"] in ("perk", "feat") for p in site.pages))
        self.assertEqual(site.by_slug["construction"]["k"], "item")
        self.assertIn("cat-skills.html", layout.rail(site))
        for guide in ("guide-crafting", "guide-skills"):
            self.assertIn("skill-construction.html", layout.view_guide(site, site.by_slug[guide]))

    def test_level_tables(self):
        for sid, skill in self.skills.items():
            with self.subTest(skill=sid):
                page = self.site.by_slug["skill-" + slugify(sid)]
                rendered = layout.view_page(self.site, page, lambda _: None)
                self.assertIn("How to Level Up", rendered)
                self.assertIn("Perks by Level", rendered)
                self.assertNotRegex(rendered, r"href=['\"]#(?:skill|perk)-")
                body = dict(page["sec"])["Perks by Level"]
                rows = re.findall(r'<th scope="row">(\d+)<br><small>[^<]+</small></th><td>(.*?)</td></tr>', body, re.S)
                levels = {int(n): html.unescape(re.sub("<[^>]+>", "", text)) for n, text in rows}
                self.assertEqual(list(levels), sorted(levels))
                for unlock in skill["unlocks"]:
                    self.assertIn(unlock["text"], levels[unlock["level"]])
                for branch in skill["branches"]:
                    for node in branch["nodes"]:
                        row = levels[node["level"]]
                        self.assertIn(node["name"] + " · " + branch["name"], row)
                        self.assertIn(node["text"], row)

    def test_carpenter_and_xp_overrides(self):
        def section(skill, title):
            return dict(self.site.by_slug["skill-" + skill]["sec"])[title]
        perks = section("construction", "Perks by Level")
        self.assertIn("Fine Work</strong> · Carpenter · Requires Heirloom", perks)
        self.assertIn("Logs", section("logging", "XP Examples"))
        self.assertNotIn("Logs", section("mining", "XP Examples"))
