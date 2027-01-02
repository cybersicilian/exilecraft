"""Protect native page routes, unabridged lists and the public wiki's current inputs."""
import contextlib
import io
import json
import re
import sys
import unittest
from html import unescape
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

import build
import fetch_jars
import jardata
import layout
from catalogues import Catalogues
from paging import PAGE_SIZE, page_url, table_pages
from recipe_pages import GRIDS, USES
from sitegen import check_size, compact_cycles, legacy_categories
from views import Site


class Lists(unittest.TestCase):
    def setUp(self):
        temp = TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.out = Path(temp.name)
        self.html = {}

    def book(self, pages, recipes=()):
        data = dict(meta={}, pages=pages, guides=[], items={}, tags={}, mods={}, fluids={"pack:water": "Water"}, recipes=recipes)
        site = Site(data, lambda spec: None)

        def write(name, title, body):
            self.assertNotIn(name, self.html)
            self.html[name] = body

        return Catalogues(site, write, self.out)

    def test_article_links_room_data_and_history(self):
        from article_reference import disambiguate, notes, room_effects
        entries = [
            dict(s="oak-door", t="Door", k="block", id="minecraft:oak_door"),
            dict(s="iron-door", t="Door", k="block", id="minecraft:iron_door", inventory=True),
            dict(s="bead", t="Garnet Bead", k="item", id="exile_commons:garnet_bead"),
        ]
        book = self.book(entries)
        site = book.site
        site.w["rooms"] = {"tags": {"doors": [entries[0]["id"], entries[1]["id"]]},
                           "rules": {"minecraft:oak_door": {"category": "decor", "value": 3}}}
        room_effects(site)
        notes(site)
        index = disambiguate(site, book.write, "Wiki")
        self.assertEqual(len(index), 1)
        slug = index[0][1]
        for page in entries[:2]:
            self.assertIn(page["s"] + ".html", self.html[slug + ".html"])
            self.assertEqual(page["namesakes"], slug)
            self.assertIn("heat and moisture", page["room_effects"][0][1][0])
        body = layout.view_page(site, entries[0], lambda _: None, book)
        self.assertIn("Base value 3", body)
        self.assertIn('id="changelog"', body)
        body = layout.view_page(site, entries[2], lambda _: None, book)
        self.assertLess(body.index('id="fun-facts"'), body.index('id="changelog"'))

    def test_inventory_only_use_has_a_permanent_grid(self):
        source = dict(t="Flax", id="test:flax", s="flax", k="item", inventory=True, ru=[0])
        row = {"id": "test:oil", "in": [{"o": ["test:flax"]}], "out": [{"fl": "pack:water"}],
               "ty": "test:press", "st": "Press"}
        book = self.book([source], [row])
        href = book.recipes.targets[0]
        name, anchor = href.split("#")
        self.assertIn(f'id="{anchor}"', self.html[name])
        self.assertIn('class="cui"', self.html[name])

    def test_budgets_measure_the_encoded_page(self):
        check_size("entry.html", "é" * (96 * 1024))
        with self.assertRaisesRegex(ValueError, "entry.html"):
            check_size("entry.html", "é" * (96 * 1024 + 1))
        with self.assertRaisesRegex(ValueError, "Getting Started"):
            check_size("guide-getting-started.html", "<tr></tr>" * 11)

    def test_letter_jumps_and_act_zero(self):
        data = [{"s": f"thing-{i}", "t": f"Item {i:03d}", "k": "item", "c": ["Act 0"], "a": 0}
                for i in range(PAGE_SIZE * 2)]
        data.append({"s": "zinc", "t": "The Zinc Block", "k": "block", "c": ["Act 0"], "a": 0})
        book = self.book(data[::-1])
        landing = layout.view_category(book.site, "Act 0", book)
        self.html["cat-act-0.html"] = landing
        self.assertIn('href="cat-act-0--p3.html#letter-Z"', landing)
        self.assertIn('id="letter-Z"', self.html["cat-act-0--p3.html"])
        index = json.loads((self.out / "cat-act-0.json").read_text())
        self.assertEqual([r[0] for r in index], [p["s"] for p in data])
        self.assertEqual({r[4] for r in index}, {0})
        for i, count in enumerate((PAGE_SIZE, PAGE_SIZE, 1), start=1):
            text = self.html[page_url("cat-act-0", i)]
            self.assertEqual(text.count('data-a="0"'), count)
            self.assertEqual(text.count('rel="next"'), 2 if i < 3 else 0)
        summary = book.overview({"s": "intro", "t": "First Steps"}, data, "Act 0")
        self.assertIn("cat-act-0.html?kind=block", summary)
        self.assertNotIn("<table", summary)
        self.assertEqual(len(self.html), 3)

    def test_long_sources_link_to_all_members(self):
        rows = [{"s": f"tree-{i}", "t": f"Tree {i:03d}", "k": "block"} for i in range(120)]
        book = self.book(rows)
        summary = book.related({"s": "bark", "t": "Bark"}, "trees", "Trees", rows)
        self.assertIn("View All 120", summary)
        self.assertNotIn("Tree 119", summary)
        self.assertIn("Tree 119", self.html["browse-bark--trees--p2.html"])

    def test_catalogue_columns_are_consistent_across_slices(self):
        rows = [dict(s=f"leaf-{i}", t=f"Leaves {i}", k="block", a=0) for i in range(70)]
        rows[-1]["a"] = 3
        book = self.book(rows)
        first = book.pages("cat-blocks", "Blocks", "<h1>Blocks</h1>", rows)
        for body in (first, self.html["cat-blocks--p2.html"]):
            self.assertIn('data-cols="act"', body)
            self.assertIn('colspan="2"', body)
            self.assertNotIn("<th>Type</th>", body)
            self.assertNotIn("<th>Mod</th>", body)

    def test_variants_share_one_source_link_per_method(self):
        pages = [dict(s=f"leaf-{i}", t=f"Leaves {i}", k="block") for i in range(70)]
        book = self.book(pages)
        source = dict(t="Stick", s="stick", k="item", fr=[("Gather", p["s"]) for p in pages] * 2)
        body = layout.view_page(book.site, source, lambda _: None, book)
        self.assertIn("View All 70", body)
        rows = json.loads((self.out / "browse-stick--source-0.json").read_text())
        self.assertEqual(len(rows), len({row[0] for row in rows}))

    def test_retired_jar_keeps_its_bookmark_and_equivalent(self):
        wiki = build.Wiki()
        wiki.page("create:white_sail", id="create:white_sail", k="block", t="Windmill Sail")
        wiki.page("candy", t="§eCandy Cane Block", k="block")
        with patch.object(build, "W", wiki), patch.object(build, "LEDGER_MODS", {"create_wooden_sails": "Wooden sails"}), \
                patch.object(build, "LEDGER_CHANGES", {}):
            build.ledger_mod_pages(False)
            build.finalize(None, False, False)
            mod = wiki.pages["mod:create_wooden_sails"]
            self.assertEqual(mod["slug"], "create-wooden-sails")
            self.assertEqual(mod["sub"], "Equivalents")
            self.assertIn("#windmill-sail", build.resolve_tokens(mod["d"]))
            self.assertEqual(wiki.pages["candy"]["slug"], "ecandy-cane-block")
            self.assertEqual(wiki.pages["candy"]["t"], "Candy Cane Block")

    def test_item_rename_preserves_bookmarks_and_never_overwrites_an_article(self):
        old = self.out / "pixie-dust.html"
        legacy_categories(self.out)
        self.assertFalse(old.exists())
        (self.out / "resonant-pixie-dust.html").write_text("Resonant Pixie Dust")
        legacy_categories(self.out)
        self.assertIn('href="resonant-pixie-dust.html"', old.read_text())
        old.write_text("Another item")
        legacy_categories(self.out)
        self.assertEqual(old.read_text(), "Another item")

    def test_short_list_has_no_extra_pages(self):
        book = self.book([{"s": "cherry", "t": "Cherry", "k": "item", "c": ["Items"]}])
        self.assertIn("cherry.html", layout.view_category(book.site, "Items", book))
        self.assertFalse(self.html)
        self.assertFalse(list(self.out.iterdir()))

    def test_every_use_links_to_its_exact_grid(self):
        ids = list(range(121))
        source = {"s": "ore", "t": "Ore", "ru": ids, "k": "item"}
        output = {"s": "ingots", "t": "Ingots", "rc": ids, "k": "item"}
        recipes = [{"id": f"test:{i}", "st": "Press", "in": [{"o": ["test:ore"]}],
                    "out": [{"o": [f"test:bar_{i}"]}]} for i in ids]
        book = self.book([source, output], recipes)
        self.assertIn('href="#uses"', book.recipes.shortcuts(source))
        self.assertIn('href="#crafting"', book.recipes.shortcuts(output))
        self.html["ore.html"] = book.recipes.render(source)
        self.html["ingots.html"] = book.recipes.render(output)
        self.assertNotIn("Showing 120", self.html["ore.html"])
        self.assertEqual(self.html["ore.html"].count("#recipe-"), USES)
        self.assertEqual(self.html["ingots.html"].count('id="recipe-'), GRIDS)
        self.assertIn('href="ore--uses--p6.html#uses" rel="last"', self.html["ore.html"])
        self.assertIn("ore.html#uses", self.html["ore--uses--p2.html"])
        self.assertIn("ingots.html#crafting", self.html["ingots--p2.html"])
        rows = json.loads((self.out / "ore--uses.json").read_text())
        self.assertEqual(len(rows), len(ids))
        for i, row in enumerate(rows):
            page, fragment = re.search(r'href="([^"]+)#([^"]+)"', row).groups()
            self.assertEqual(page, page_url("ingots", i // GRIDS + 1))
            self.assertIn(f'id="{fragment}"', self.html[page])
            use_page = page_url("ore--uses", i // USES + 1) if i >= USES else "ore.html"
            self.assertIn(row, self.html[use_page])

    def test_short_used_in_table_links_to_grid_and_jumps_to_available_sections(self):
        source = {"s": "ore", "t": "Ore", "ru": [0], "k": "item", "id": "test:ore"}
        output = {"s": "ingot", "t": "Ingot", "rc": [0], "k": "item", "id": "test:ingot"}
        recipe = {"id": "test:press", "st": "Press", "in": [{"o": ["test:ore"], "n": 3}],
                  "out": [{"o": ["test:ingot"]}]}
        book = self.book([source, output], [recipe])
        material = layout.view_page(book.site, source, lambda _: None, book)
        product = layout.view_page(book.site, output, lambda _: None, book)
        self.assertIn('href="#uses"', material)
        self.assertIn('id="uses"', material)
        self.assertIn('href="ingot.html#recipe-test-press"', material)
        self.assertNotIn("ore--uses.json", material)
        self.assertIn('href="#crafting"', product)
        self.assertIn('id="crafting"', product)
        self.assertIn('id="recipe-test-press"', product)
        self.assertIn('class="cui"', product)
        self.assertIn('class="cui"', material)
        self.assertNotIn('Recipe Diagram</summary>', product)
        self.assertIn('aria-label="3 × Ore"', material)

    def test_unindexed_fluid_and_colliding_recipe_names(self):
        ids = list(range(GRIDS + 1))
        source = {"s": "ice", "t": "Ice", "ru": ids, "k": "item"}
        rows = [{"id": f"recipe:{'.' * i}melt", "in": [{"o": ["item:ice"]}], "out": [{"fl": "pack:water", "n": 25}]}
                for i in ids]
        book = self.book([source], rows)
        html = book.recipes.render(source)
        self.assertIn("25 mB Water", html)
        links = re.findall(r'href="([^"]+)#(recipe-[^"]+)"', html)
        self.assertEqual(len(set(links)), len(rows))
        for page, fragment in links:
            self.assertEqual(self.html[page].count(f'id="{fragment}"'), 1)

    def test_field_directory_and_journal(self):
        codes = [f"step-{i}" for i in range(411)]
        rows = "".join(f'<tr data-match data-code="{s}"><td>{s}</td></tr>' for s in codes)
        grid = f'<div class="tw"><table class="wt fg-table fg-directory"><tbody>{rows}</tbody></table></div>'
        header = '<section data-overview><table><tbody><tr><td>Guide</td></tr></tbody></table></section>'
        directory = header + '<details data-directory id="directory">' + grid + "</details>"
        pages = list(table_pages(self.out, "guide", directory, True))
        self.assertEqual(len(pages), 7)
        self.assertIn('guide--p2.html#directory', pages[0])
        self.assertIn("<details open data-directory", pages[-1])
        self.assertTrue(all(header in page for page in pages))
        self.assertEqual("".join(json.loads((self.out / "guide--rows.json").read_text())), rows)
        journal = '<div data-journal></div>' + grid
        for page in table_pages(self.out, "notes", journal, True):
            self.assertIn('data-codes="' + " ".join(codes) + '"', page)
            self.assertLessEqual(page.count("data-match"), PAGE_SIZE)

    def test_plain_tables_and_field_grids(self):
        rows = "".join(f"<tr><td>Ore {i}</td></tr>" for i in range(1273))
        for field, style in [(True, 'class="wt fg-table" data-grid'), (False, "class='wt'")]:
            grid = f'<div class="tw"><table {style}><tbody>{rows}</tbody></table></div>'
            pages = list(table_pages(self.out, "test", grid, field))
            self.assertEqual(len(pages), 22)
            self.assertNotIn("Ore 1272", pages[0])
            self.assertIn("Ore 1272", pages[-1])
            self.assertEqual(sum(page.count("Ore ") for page in pages), 1273)

    def test_cycles_share_only_exact_escaped_sets(self):
        site = self.book([]).site
        site.w["items"]["test:one"] = {"t": """Ore's <bar> "I" """}
        cycle = site.cycle(["test:one", "test:two"])
        html = compact_cycles(f"<span{cycle}></span><span{cycle}></span>")
        first, second = re.findall(r"data-cyc='([^']+)'", html)
        self.assertEqual(json.loads(unescape(first))[0][1], site.w["items"]["test:one"]["t"])
        self.assertEqual(second, "0")
        self.assertNotIn("<bar>", html)

    def test_stale_or_failed_fetch_is_not_a_recipe_source(self):
        paths = ("current.jar", "old.jar", "failed.jar")
        for name in paths:
            (self.out / name).write_bytes(b"sample")
        self.assertEqual(len(jardata.jar_files(self.out)), 3)
        jobs = [(n, "", None, None) for n in ("current.jar", "valid.zip", "failed.jar")]
        (self.out / "valid.zip").write_bytes(b"sample")
        with patch.object(fetch_jars, "DEST", self.out), patch.object(fetch_jars, "jobs", return_value=jobs), \
                patch.object(fetch_jars, "bedrock_jobs", return_value=[]), patch.object(sys, "argv", ["fetch_jars.py"]), \
                patch.object(fetch_jars, "fetch", side_effect=lambda n, *_: "hash mismatch" if n == "failed.jar" else "cached"), \
                contextlib.redirect_stdout(io.StringIO()):
            fetch_jars.main()
        with patch.object(build, "read_jar") as read:
            self.assertEqual(build.read_jars(str(self.out)), 2)
        self.assertEqual([call.args[0].name for call in read.call_args_list], ["current.jar", "valid.zip"])
        self.assertTrue((self.out / "old.jar").exists())


if __name__ == "__main__":
    unittest.main()
