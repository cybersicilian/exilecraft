"""Render the current Ledger plans and follow their public wiki links."""
from collections import Counter
from html import unescape
import json
import re
import unittest

import layout
from advancements import Atlas, slug
from construction_pages import ConstructionPages, HERE, address
from sitegen import check_size, compact_cycles, player_page
from views import Site


class ConstructionTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        pages = [dict(s="mesh", id="exile_core:riddle_mesh", k="block", t="Sifter Mesh"),
                 dict(s="flint", id="minecraft:flint", k="item", t="Flint", inventory=True),
                 dict(s="bricks", id="minecraft:bricks", k="block", t="Bricks"),
                 dict(s="skill-engineering", k="skill", t="Engineering"),
                 dict(s="act-zero", k="act", a=0, t="Landfall")]
        site = Site(dict(meta={}, pages=pages, guides=[], items={}, recipes=[], tags={}, mods={}), lambda _: None)
        cls.atlas = Atlas(site)
        cls.plans = ConstructionPages(cls.atlas)
        cls.pages = {}
        rail = layout.rail(site)

        def write(name, title, body, desc=""):
            body = cls.plans.annotate(name, body)
            page = compact_cycles(player_page(layout.shell(title, body, rail, name, "test", desc)))
            check_size(name, page)
            cls.pages[name] = page

        cls.index = cls.plans.write(write, "Starfall Wiki")

    def test_dressing_line(self):
        from construction_pages import batches
        from player_tables import ore_bands
        bands = ore_bands(self.plans.site)
        self.assertEqual(28, bands.count('scope="row"'))
        for label in ("Lead (Regional Deposit)", "Lunar Titanium", "Lunar Nickel", "Lunar Spodumene"):
            self.assertEqual(1, bands.count(label))
        for host in ("exile_core:arrastra", "exile_core:rocker_box"):
            page = self.pages[address(host) + ".html"]
            self.assertIn("Automation and Fittings", page)
            self.assertIn("Hologram", page)
            jobs = batches(self.plans.families[host][0])
            self.assertIn("minecraft:raw_copper" if host.endswith("arrastra") else "create:crushed_raw_copper",
                          [job["input"] for job in jobs])
            self.assertTrue(all(("extra" in job) == host.endswith("arrastra") for job in jobs))

    def test_complete_plans_and_layers(self):
        plans = self.plans
        self.assertEqual({r[1] + ".html" for r in self.index}, set(self.pages))
        self.assertEqual(len(set(plans.titles.values())), len(plans.families))
        for host, rows in plans.families.items():
            with self.subTest(host=host):
                page = self.pages[address(host) + ".html"]
                self.assertIn(address(host) + ".html", self.pages["multiblocks.html"])
                self.assertTrue(plans.uses[host])
                self.assertTrue(plans.act_steps(host))
                for row in rows:
                    self.assertEqual(page.count(f'id="{row["id"]}"'), 1)
                    block = page.split(f'id="{row["id"]}"')[1].split("<h2")[0]
                    counts = Counter()
                    for key, n in re.findall(r'<code>(.)</code>.*?<td class="num">(\d+)', block):
                        item = row["choices"][unescape(key)]
                        if item not in ("air", "any"):
                            counts[item] += int(n)
                    self.assertEqual(counts, row["counts"])
                    layers = []
                    for start, end, grid in re.findall(r'<pre [^>]*aria-label="Layers? (\d+)(?:–(\d+))?"[^>]*>(.*?)</pre>', block, re.S):
                        self.assertEqual(int(start), len(layers) + 1)
                        layers.extend([unescape(grid).replace("·", " ").splitlines()] * (int(end or start) - int(start) + 1))
                    self.assertEqual(layers, row["layers"])
        self.assertIn('href="#kiln_2_mirrored"', self.pages["build-exile-core-kiln.html"])
        self.assertGreaterEqual(len(plans.families["hbm:rbmk"]), 17)

    def test_first_run_on_goals_and_plans(self):
        self.assertIn("class=", self.pages["build-exile-core-fortifications-frost-spire.html"])
        for host in self.plans.families:
            self.assertIn("<h2>First Run</h2>", self.pages[address(host) + ".html"])
        for key, instructions in self.plans.instructions.items():
            page = self.plans.annotate(key + ".html", "<article><h1>Goal</h1></article>")
            self.assertIn(instructions, page, key)
        self.assertIn("16 RPM", self.pages["build-exile-core-power-loom.html"])

    def test_production_routes_link_to_the_ledger(self):
        goal = "exile_frontier:shards_and_steam/working_the_line"
        title = self.atlas.text(goal)
        link = self.atlas.link(goal)
        self.assertIn(link, self.pages["build-exile-core-power-loom.html"])
        for name, html in {**self.pages, **self.plans.instructions}.items():
            if title in html:
                self.assertEqual(html.count(title), html.count(link), name)
        self.assertNotIn(link, self.plans.instructions[slug(goal)])

    def test_links_and_anchors(self):
        field = json.loads((HERE / "field/sections/blueprints.json").read_text())
        self.assertIn("field-pin-a-building-guide", {row["slug"] for row in field})
        for name, page in self.pages.items():
            for path, anchor in re.findall(r'href="((?:multiblocks|build-[\w-]+)\.html|)#([^"]+)"', page):
                self.assertIn(f'id="{anchor}"', self.pages[path or name], (name, anchor))
        routes = json.loads((self.atlas.assets / "progress/routes.json").read_text())
        for rid, route in routes.items():
            if "plan" not in route or rid not in self.atlas.nodes:
                continue
            name = slug(rid) + ".html"
            build = address(route["plan"]["family"]) + ".html"
            self.assertIn(f'href="{name}"', self.pages[build])
            hub = self.plans.annotate(name, self.atlas.hub(rid))
            self.assertIn(f'href="{build}"', hub)

    def test_context_links(self):
        def article(name, body=""):
            return self.plans.annotate(name + ".html", "<h1>Title</h1>" + body)

        for key in ("mesh", "act-zero", "flint", "guide-getting-started"):
            self.assertIn("build-exile-core-gravel-riddle.html", article(key))
            self.assertIn("Related Advancements", article(key))
        self.assertIn('href="flint.html"', self.pages["build-exile-core-gravel-riddle.html"])
        step = slug("exile_core:landfall/awake") + ".html"
        self.assertIn(step, article("flint"))
        self.assertEqual(article("flint", f'<a href="{step}">Awake</a>').count(step), 1)
        self.assertEqual(article("bricks").count("frame_kiln.html"), 1)
        self.assertIn("multiblocks.html", article("guide-progression"))
        self.assertIn("adv-exile_core-engineering-grand_assembly.html", article("skill-engineering"))
        self.assertEqual(article("unrelated"), "<h1>Title</h1>")
