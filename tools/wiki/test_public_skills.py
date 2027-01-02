"""Check every published skill against the game's own level and branch tables."""
import html
import re
import unittest
from collections import Counter
from pathlib import Path
from unittest.mock import patch

import build
import layout
from player_sources import english
from player_tables import backgrounds, classes, read, species
from perk_graph import tree
from wiki_symbols import TOKEN, gui, heading_icons, mark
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

    def test_skill_paths(self):
        for sid, skill in self.skills.items():
            with self.subTest(skill=sid):
                page = self.site.by_slug["skill-" + slugify(sid)]
                self.assertEqual(page["sp"], gui(f"ledger/skill/{sid}"))
                rendered = layout.view_page(self.site, page, lambda _: None)
                self.assertIn("How to Level Up", rendered)
                self.assertNotRegex(rendered, r"""href=['"](?:#skill-|perk-[^'"]+\.html)""")
                body = dict(page["sec"])["Perks by Level"]
                panels = dict(re.findall(r'<div id="perk-([^"]+)">(.*?)</article>', body, re.S))
                nodes = [n for b in skill["branches"] for n in b["nodes"]]
                self.assertEqual(len(panels), len(nodes))
                self.assertEqual(body.count("data-key="), len(nodes))
                levels = sorted({n["level"] for n in nodes})
                for lane, branch in enumerate(skill["branches"]):
                    previous = ""
                    for node in branch["nodes"]:
                        key = slugify(node["id"])
                        parent = slugify(node["requires"]) if "requires" in node else previous
                        level = node["level"]
                        self.assertIn(f'data-key="{key}" data-parent="{parent}" data-lane="{lane}" '
                                      f'data-column="{levels.index(level)}" data-level="{level}"', body)
                        self.assertIn(f'aria-controls="perk-{key}"', body)
                        self.assertEqual(body.count(f'data-to="{key}"'), 2)
                        self.assertEqual(body.count(mark(f'perk/{sid}/{node["id"]}')), 2)
                        text = html.unescape(re.sub("<[^>]+>", " ", panels[key]))
                        how = node.get("how") or ""
                        for term in [node["name"], branch["name"], f"Level {level}", f"{total_xp(level):,} XP",
                                     node.get("needs"), how.removeprefix("Works by itself: ")]:
                            if term:
                                self.assertIn(term, text)
                        if node["text"].casefold().rstrip(".") not in text.casefold():
                            self.assertIn("Passive", text)
                            self.assertLessEqual(Counter(re.findall(r"[\w'+-]+", node["text"].casefold())),
                                                 Counter(re.findall(r"[\w'+-]+", how.casefold())))
                        if parent:
                            self.assertIn(f'href="#perk-{parent}"', panels[key])
                            self.assertIn(parent, panels)
                        previous = key

    def test_unlocks_and_bonuses(self):
        for sid, skill in self.skills.items():
            sec = dict(self.site.by_slug["skill-" + slugify(sid)]["sec"])
            rows = re.findall(r'<th scope="row">(\d+)</th><td>(.*?)</td><td>(.*?)</td></tr>',
                              sec.get("Automatic Unlocks", ""), re.S)
            expected = sorted(skill["unlocks"], key=lambda u: u["level"])
            self.assertEqual(len(rows), len(expected), sid)
            for (level, xp, text), unlock in zip(rows, expected):
                self.assertEqual(int(level), unlock["level"])
                self.assertEqual(xp, f"{total_xp(int(level)):,}")
                self.assertIn(mark(f"unlock/{sid}/{level}"), text)
                self.assertIn(unlock["text"], html.unescape(text))
            for bonus in skill.get("bonuses", []):
                if "pending" not in bonus:
                    self.assertIn(mark(f'bonus/{sid}/{bonus["stat"].split(".")[-1]}'), sec["Automatic Bonuses"])

    def test_character_guide_uses_collected_sprites(self):
        available = set(self.site.w["inline_icons"])
        available.update(p["sp"]["i"] for p in self.site.pages if p["k"] == "background")
        for make_table in (backgrounds, classes, species):
            markup = make_table(self.site)
            artwork = TOKEN.findall(markup)
            self.assertGreaterEqual(len(artwork), markup.count('<th scope="row">'))
            self.assertFalse(set(artwork) - available)

    def test_every_sprite_exists(self):
        root = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/assets/exile_core/textures"
        icons = set(self.site.w["inline_icons"])
        for page in self.site.pages:
            if page["k"] in ("background", "skill"):
                icon = page["sp"]["i"]
                if page["k"] == "background":
                    self.assertTrue(icon.startswith("exile_core:gui/sprites/background/"))
                icons.add(icon)
        self.assertTrue(any("/background/" in key for key in icons))
        for key in icons:
            path = root / (key.removeprefix("exile_core:") + ".png")
            self.assertTrue(path.is_file(), key)

    def test_field_badges_follow_links(self):
        skill = '<summary><a href="skill-construction.html">Construction</a></summary>'
        perk = '<h3><a href="skill-construction.html#perk-joinery">Joinery</a> · 5</h3>'
        unrelated = '<h3><a href="heirloom.html">Heirloom</a></h3>'
        site = Site(self.site.w, lambda spec: spec["i"].split("/")[-1] + ".png")
        output = heading_icons(site, skill + perk + unrelated)
        self.assertIn('<summary data-pic="construction">', output)
        self.assertIn('<h3 data-pic="joinery">', output)
        plain = heading_icons(site, '<summary>Construction</summary><h3>Joinery · 5</h3>')
        self.assertIn('<summary data-pic="construction">', plain)
        self.assertIn('<h3 data-pic="joinery">', plain)
        self.assertIn(unrelated, output)
        self.assertEqual(output, heading_icons(site, output))

    def test_explicit_prerequisite(self):
        def node(key, level, **extra):
            return dict(id=key, name=key, level=level, text="Effect", **extra)
        data = dict(skill="test", branches=[
            dict(name="A", nodes=[node("start", 5), node("first", 10)]),
            dict(name="B", nodes=[node("other", 5), node("next", 10, requires="start")])])
        body = tree(data, {5: 388, 10: 1154})
        self.assertIn('data-key="next" data-parent="start"', body)
        self.assertIn('data-to="next" d="M1 1H2V3H3"', body)
        self.assertIn('data-to="next" d="M1 1V2H3V3"', body)

    def test_carpenter_and_xp_overrides(self):
        def section(skill, title):
            return dict(self.site.by_slug["skill-" + skill]["sec"])[title]
        perks = section("construction", "Perks by Level")
        self.assertIn('data-key="fine-work" data-parent="heirloom"', perks)
        self.assertIn('<a href="#perk-heirloom">Heirloom</a>', perks)
        self.assertIn(mark("perk/construction/fine_work"), perks)
        for key, time in [("joinery", "two ticks"), ("fine-work", "one tick")]:
            description = perks.split(f'id="perk-{key}"')[1].split("</article>")[0]
            self.assertIn(time, description)
            self.assertNotIn("opens in the inventory", description)
            self.assertIn("inventory", description)
            self.assertIn("Passive", description)
        self.assertIn("#minecraft:logs", section("logging", "XP Examples"))
        self.assertNotIn("#minecraft:logs", section("mining", "XP Examples"))
