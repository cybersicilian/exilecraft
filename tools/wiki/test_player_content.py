"""Regression checks for the public guides, live game tables and entry copy."""
import re
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

import build
import layout
import sitegen
from advancements import Atlas, slug
from player_content import clean_gate, lead, prepare
from player_sources import Copy, english, specimens
from player_tables import CORE, read, rules
from player_text import player_line, player_title
from views import Site


class ReadingPaths(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        wiki = build.Wiki()
        wiki.page("act:0", t="Landfall", k="act", a=0, slug="landfall")
        wiki.page("minecraft:campfire", id="minecraft:campfire", t="Campfire", k="block", slug="campfire")
        wiki.page("exile_frontier:tolling_ring", id="exile_frontier:tolling_ring",
                  t="The Tolling Ring", k="boss", a=1, order=1, slug="the-tolling-ring")
        wiki.page("npc", t="Sapper", k="npc", m="exile_frontier", slug="sapper")
        wiki.page("npc2", t="Peddler", k="npc", m="exile_frontier", slug="peddler")
        with patch.object(build, "W", wiki), patch.object(build, "TITLE_MAP", {}):
            data = build.export()
            data["guides"] = build.guides(None, False)
        data["meta"] = {"reference": False}
        data["acts"] = {"0": "Landfall"}
        cls.site = Site(data, lambda _: None)
        cls.atlas = Atlas(cls.site)
        prepare(cls.site, cls.atlas)

    def test_starter_has_a_link_instead_of_a_catalogue(self):
        site = self.site
        guide = site.by_slug["guide-getting-started"]
        body = layout.view_guide(site, guide)
        self.assertIn("landfall.html", body)
        self.assertIn("guide-knapping.html", body)
        self.assertIn("guide-shelter.html", body)
        self.assertNotIn("<table", body)
        self.assertEqual(body.count("<li>"), 4)
        self.assertLess(len(layout.first_text(body).split()), 225)
        page = layout.shell("Getting Started", body, layout.rail(site), "guide-getting-started.html", "test")
        sitegen.check_starter(page)
        with self.assertRaises(ValueError):
            sitegen.check_starter(page + '<tr data-a="0"></tr>' * 11)
        with self.assertRaises(ValueError):
            sitegen.check_starter(page + "x" * 16384)

    def test_retired_category_links_and_existing_pages(self):
        with TemporaryDirectory() as dest:
            out = Path(dest)
            for name in ("all.html", "guide-progression.html", "cat-placeholder-art.html"):
                (out / name).write_text("existing")
            sitegen.legacy_categories(out)
            self.assertIn('href="guide-progression.html"', (out / "cat-in-the-progression-ledger.html").read_text())
            self.assertIn('href="all.html"', (out / "cat-pages-without-a-sprite.html").read_text())
            self.assertEqual((out / "cat-placeholder-art.html").read_text(), "existing")

    def test_explicit_and_incidental_references(self):
        wiki = build.Wiki()
        wiki.page("ring", t="Ring", k="block", slug="ring")
        wiki.page("band", t="Silver Band", k="block", slug="band")
        with patch.object(build, "W", wiki), patch.object(build, "TITLE_MAP", {}):
            title_re = build.build_title_re()
            text = build.autolink("A ring of bells. Wear a silver band.", title_re, "other", set(), player=True)
            self.assertIn("A ring of bells.", text)
            self.assertIn("href='#band'", text)
            self.assertIn("href='#ring'", build.autolink("A ring of bells.", title_re, "other", set()))

    def test_guide_links_and_table_tokens(self):
        targets = {slug(rid) for rid in self.atlas.nodes}
        for g in self.site.w["guides"]:
            with self.subTest(guide=g["s"]):
                html = layout.view_guide(self.site, g)
                self.assertNotRegex(html, r"\{\{|\[\[|[\x01-\x06]")
                for target in re.findall(r"""href=['"]([^'"]+)\.html['"]""", html):
                    if target.startswith("adv-"):
                        self.assertIn(target, targets)
                    if target.startswith("guide-"):
                        self.assertIn(target, self.site.by_slug)
        self.assertEqual(self.site.by_slug["guide-knapping"]["html"].count('role="img"'), 4)
        self.assertIn("Woodsman", self.site.by_slug["guide-character"]["html"])
        self.assertIn("Crucible", self.site.by_slug["guide-clay"]["html"])
        self.assertIn("first night", self.site.by_slug["guide-getting-started"]["topics"])

    def test_board_matches_game_and_only_links_real_ledger_steps(self):
        fights = read(build.HERE / "player/encounters.json")
        rungs = [r["entity"] for path in (rules("exile_frontier") / "boss_ladder").glob("*.json")
                 for r in read(path)["rungs"]]
        self.assertEqual(set(fights), set(rungs))
        for row in fights.values():
            self.assertTrue(row["start"] and row["counter"])
            if row.get("step"):
                self.assertIn(row["step"], self.atlas.nodes)
        ring = self.site.by_slug["the-tolling-ring"]
        self.assertIn("Cracked Tuning Fork", ring["d"])
        self.assertIn("guide-boss-ladder", self.site.guide_links[ring["s"]])

    def test_exact_sources_and_resident_conditions(self):
        campfire = self.site.by_slug["campfire"]
        self.assertIn("2 sticks above 2 logs", campfire["d"])
        self.assertIn("bow drill", dict(campfire["sec"])["How to Use It"])
        self.assertIn("guide-fire", self.site.guide_links["campfire"])
        sapper = self.site.by_slug["sapper"]["d"]
        for text in ("free bedroom", "gunpowder", "peddler.html"):
            self.assertIn(text, sapper.lower())

    def test_no_gate_fragments_or_file_names(self):
        copy = Copy({"exile_core.skill_blurb.engineering": "Build machines."})
        self.assertEqual(copy.instructions("Requires Engineering 45. Fit a shaft."), "Fit a shaft.")
        self.assertEqual(copy.instructions("See rules.json or the design document."), "")
        page = {"led": {"gate": "Found in caves; level band 10-20"}}
        clean_gate(copy, page)
        self.assertEqual(page["led"]["gate"], "Found in caves")
        self.assertEqual(lead(self.site, {"k": "item", "s": "unknown"}), "")

    def test_station_names_and_runtime_labels(self):
        wiki = build.Wiki()
        wiki.page("campfire", id="minecraft:campfire", t="Campfire", k="block", slug="campfire")
        with patch.object(build, "W", wiki):
            station = build.ledger_station("minecraft:campfire")
        self.assertEqual(station, "minecraft:campfire")
        for name in (station, "\x05minecraft:campfire\x06", "Campfire"):
            self.assertEqual(self.site.station_link(name), '<a class="station-link" href="campfire.html">Campfire</a>')
        self.assertEqual(self.site.station_link("Hammer & Tongs"),
                         '<a class="station-link" href="process-hammer-tongs.html">Hammer &amp; Tongs</a>')
        self.assertEqual(player_title("Camp Banner of the %s"), "Camp Banner")
        self.assertEqual(player_title("Container [%1$s]"), "Container")
        self.assertEqual(player_line("Max rate: %s%%"), "")
        self.assertEqual(player_line("DIGITAL_ADAPTER"), "")
        self.assertEqual(player_line("[color=light_purple]Summons Shipbreaker.[/color]"), "Summons Shipbreaker.")

    def test_herbarium_never_labels_an_entire_material_family(self):
        pages = [
            {"t": "Lemon Sapling", "k": "block", "s": "lemon", "id": "exile_core:lemon_sapling"},
            {"t": "Planks", "k": "block", "s": "group", "id": "minecraft:oak_log", "var": [["other", "Other", 1]]},
        ]
        site = Site({"pages": pages, "guides": []}, lambda _: None)
        lang = english()
        specimens(site, lang, Copy(lang))
        self.assertIn("Savanna lemon trees", dict(pages[0]["sec"])["Herbarium"])
        self.assertNotIn("sec", pages[1])

    def test_locations_and_ledger_instructions(self):
        page = {"led": {"gate": "from wake, levels 1-5"}}
        clean_gate(Copy({}), page)
        self.assertEqual(page["led"]["gate"], "From the Wake ring, levels 1-5")
        text = self.atlas.about("exile_frontier:tolling_ring/wooden_chest")
        self.assertIn("copper ingot", text)
        self.assertNotIn("Construction level", text)

    def test_brew_ingredient_lists_belong_to_individual_tiers(self):
        wiki = build.Wiki()
        wiki.lang.update(english())
        roots = [("core", CORE.parents[2])]
        with patch.object(build, "W", wiki), patch.object(build, "ALL_ROOTS", roots):
            build.read_alchemy()
        flask = wiki.pages["potion:life_flask"]
        self.assertNotIn("Ingredients", dict(flask["ib"]))
        rows = dict(flask["sec"])["Brewing by Tier"].split("</tr>")
        self.assertIn("Yarrow", rows[1])
        self.assertNotIn("Mercury", rows[1])
        self.assertIn("Mercury", rows[2])
        self.assertIn("Heals over", flask["d"])

    def test_first_flask_path_reaches_the_water_map_node(self):
        water = read(CORE / "alchemy_maps/water.json")
        node = next(n for n in water["nodes"] if n["id"] == "life_flask_1")
        herbs = read(CORE / "alchemy_ingredients/roster.json")["ingredients"]
        x = y = 0
        for name in ("yarrow", "sunwort"):
            for dx, dy in herbs[name]["path"]:
                x += dx
                y += dy
                self.assertLessEqual(x*x + y*y, 6.5**2)
                for bad in water["curdles"]:
                    self.assertGreater((x - bad["x"])**2 + (y - bad["y"])**2, bad["radius"]**2)
        self.assertAlmostEqual(x, node["x"])
        self.assertAlmostEqual(y, node["y"])
        self.assertEqual(node["z"], 0)


if __name__ == "__main__":
    unittest.main()
