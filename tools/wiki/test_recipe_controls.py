"""Public recipe controls must retain exact choices and working destinations."""
import json
import re
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory

import build
from recipe_chain import RecipeIndex
from recipe_pages import RecipePages
from views import Site
from wiki_stations import StationMentions, assign_grids


def sample(recipes=()):
    planks = ["test:oak", "test:ash", "test:birch"]
    pages = [dict(t="Crafting Stump", k="block", s="crafting-stump"),
             dict(t="Tongs", k="item", s="tongs", id="test:tongs", rc=list(range(len(recipes)))),
             dict(t="Deployer", k="block", s="deployer", id="create:deployer"),
             dict(t="Ash", k="item", s="ash", id="test:ash")]
    return Site(dict(meta={}, pages=pages, guides=[], recipes=list(recipes), items={},
                     tools=[], tags={"test:planks": planks, "test:dry": planks[1:]}),
                lambda spec: None)


def recipe(slot):
    return {"id": "test:tongs", "ty": "test:heat", "st": "Heat & Fold",
            "in": [dict(slot, n=2)], "g": [[slot, slot]], "out": [{"o": ["test:tongs"]}]}


class RecipeControls(unittest.TestCase):
    def test_single_match_stays_a_tag_in_both_grid_and_breakdown(self):
        r = recipe({"tag": "test:planks", "o": ["test:ash"]})
        site = sample([r])
        page = site.recipe_table([0], "Crafting")
        self.assertEqual(page.count('class="gs" data-choices'), 2)
        self.assertEqual(page.count('data-tag="test:planks"'), 2)
        self.assertEqual(page.count('data-pos="0"'), 2)
        self.assertNotIn('title=', page)
        self.assertNotIn('>Recipe Chain<', page)
        self.assertIn('aria-label="Recipe Chain for Tongs"', page)
        self.assertIn('href="recipe-chain.html?recipe=test:tongs"', page)
        digest, = set(re.findall(r'data-choices="([0-9a-f]+)"', page))
        with TemporaryDirectory() as tmp:
            site.ingredients.write(Path(tmp))
            raw = (Path(tmp) / "ingredients" / (digest + ".js")).read_text()
        items, allowed, tags, all_of = json.loads(raw.split('",', 1)[1].removesuffix(');\n'))
        self.assertEqual([items[i] for i in allowed], [["test:ash", "Ash", "", "ash"]])
        self.assertEqual(set(items[i][0] for i in tags[0][1]), set(site.w["tags"]["test:planks"]))
        self.assertEqual(all_of, 0)

    def test_empty_intersection_fluid_and_explicit_alternatives(self):
        site = sample()
        slot = {"o": [], "tag": "test:planks", "tags": ["test:planks", "test:dry"], "all": True}
        both = site.slot_for(slot)
        self.assertEqual(both.count('class="tag-open"'), 2)
        self.assertIn(' &amp; ', both)
        self.assertIn('class="gs" data-choices', site.ui_slot(slot))
        self.assertEqual(site.ingredients.index.slots[0][2], 1)
        liquid = {"ft": "test:water", "fl": "test:ash", "fo": ["test:ash"], "n": 50}
        self.assertIn('data-tag="test:water"', site.ui_slot(liquid))
        self.assertIn("50 mB", site.slot_for(liquid))
        self.assertIn('data-amount="50 mB"', site.ui_slot(liquid))
        self.assertIn("choice-swap", site.slot_for({"o": ["test:oak", "test:ash"]}))
        self.assertIn('data-tag="test:dry"', site.fix_links("<span class='il' data-i='#test:dry'></span>"))

    def test_wide_recipes_keep_inputs_and_outputs_together(self):
        site = sample()
        slot = {"o": ["test:ash"]}
        wide = dict(recipe(slot), g=[[slot] * 9] * 9)
        grid = site.craft_ui(wide)
        self.assertIn("repeat(9, minmax(0, 36px))", grid)
        inputs, result = grid.split('class="recipe-yield"')
        self.assertEqual(inputs.count('class="gs"'), 81)
        self.assertIn('class="arrow"', result)
        self.assertIn('class="couts"', result)

    def test_station_articles_and_process_lists_match_the_graph(self):
        r = recipe({"o": ["test:ash"]})
        site = sample([r])
        self.assertIn('href="deployer.html"', site.station_link("Create Deploying"))
        self.assertIn('href="crafting-stump.html"', site.station_link("exile_core:crafting_stump"))
        pages = {}
        with TemporaryDirectory() as tmp:
            book = RecipePages(site, lambda name, title, body: pages.update({name: body}), Path(tmp))
            site.stations.publish(book)
            row = RecipeIndex(site).recipe(r, book.targets[0])
            self.assertEqual(row[2], "Heat & Fold")
            self.assertIn('href="' + row[7] + '"', book.compact(0))
            self.assertIn('href="tongs.html#recipe-test-tongs"', pages[row[7]])
            self.assertIn('class="chain-link"', pages[row[7]])
            self.assertIn('href="ash.html"', pages[row[7]])
            site.stations.publish(book)
            self.assertEqual(pages[row[7]].count('class="usage"'), 1)

    def test_station_mentions_in_prose_respect_existing_links_and_longer_names(self):
        recipes = [dict(recipe({"o": ["test:ash"]}), st=name) for name in
                   ["Crafting Stump", "Create Deploying", "Workbench", "Casting"]]
        link = StationMentions(sample(recipes))
        page = link('<p>At a Crafting Stump, add the Deployer and Workbench.</p>', "saw.html")
        self.assertIn('href="crafting-stump.html">Crafting Stump</a>', page)
        self.assertIn('href="deployer.html">Deployer</a>', page)
        self.assertIn('href="process-workbench.html">Workbench</a>', page)
        self.assertEqual(link(page, "saw.html"), page)
        skip = ('<p>Golem Workbench and Cherry Crafting Stump. Casting a spell.</p>'
                '<code>Workbench</code><button>Crafting Stump</button>'
                '<a href="other.html"><strong>Deployer</strong></a><h1>Workbench</h1>')
        self.assertEqual(link(skip, "any.html"), skip)
        self.assertEqual(link("Use the Deployer.", "deployer.html"), "Use the Deployer.")

    def test_prose_links_respect_registries_and_leave_markup_intact(self):
        site = sample()
        site.w["reference_tags"] = {"c:lands": ("biome", ["test:ash", "test:river"])}
        text = '<a href="ash.html#test:ash">#test:planks</a> <code>#test:planks</code>'
        page = site.fix_links(text + " #test:planks, #c:lands.")
        self.assertIn(text, page)
        self.assertEqual(page.count('data-tag="test:planks"'), 1)
        self.assertEqual(page.count('data-tag="c:lands"'), 1)
        rows, _, _, _, kind = json.loads(site.ingredients.bundles["c:lands"][1])
        self.assertEqual(kind, "biome")
        self.assertFalse(any(row[3] for row in rows))  # The item Ash is not a biome.

    def test_use_progression_station_sizes_and_leave_machines_alone(self):
        # A single item per row can still require a six-cell grid.
        def tall(height):
            return dict(recipe({"o": ["test:ash"]}), ty="exile_core:shaped", g=[[{}]] * height)
        rows = [tall(h) for h in (3, 4, 5, 6)] + [recipe({"o": ["test:ash"]})]
        assign_grids(rows, [], lambda name: [])
        self.assertEqual([r["bench"] for r in rows[:-1]], [
            "exile_core:crafting_stump", "exile_core:workbench",
            "exile_core:engineering_bench", "exile_core:grand_assembly_table"])
        self.assertNotIn("bench", rows[-1])


if __name__ == "__main__":
    unittest.main()
