"""Check precise recipe and tag member destinations, including namesakes."""
import json
import re
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory

from inventory_pages import article, collect
from recipe_chain import RecipeIndex
from recipe_pages import RecipePages
from test_recipe_controls import recipe, sample
from views import Site


class InventoryPages(unittest.TestCase):
    def setUp(self):
        rows = [dict(recipe({"o": ["other:ash", "test:birch"], "tag": "test:planks"}),
                     id=f"test:tongs_{i}") for i in range(7)]
        data = sample(rows).w
        data.update(mods={"test": "Test", "other": "Other"},
                    ids={"test:alias": "tongs"},
                    fluids={"test:juice": "Apple Juice"},
                    fluid_icons={"test:juice": "juice.png"})
        data["items"] = {key: dict(t=name, sp=name + ".png") for key, name in {
            "test:ash": "Ash", "test:birch": "Birch Plank", "other:ash": "Ash", "test:inactive": "Inactive",
            "test:absent": "Absent", "test:alias": "Iron Tongs", "test:oak": "Oak Plank"}.items()}
        data["tags"]["test:planks"].append("other:ash")
        data["intermediates"] = [dict(recipe({"o": ["test:oak"]}), id="other:make_ash",
                                      out=[{"o": ["other:ash"]}])]
        collect(data, {"test:inactive"}, {"test:birch"}, {"test:oak": "Oak"}, lambda key: key != "test:absent")
        self.site = Site(data, lambda icon: icon)
        self.tmp = TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.out = Path(self.tmp.name)
        self.book = RecipePages(self.site, lambda *_: None, self.out)

    def test_exact_id_wins_without_changing_editorial_titles(self):
        site = self.site
        self.assertEqual(site.info("test:ash")["s"], "ash")
        self.assertEqual(site.by_title["ash"]["s"], "ash")
        self.assertEqual(site.info("other:ash")["s"], "inventory-other-ash")
        self.assertEqual(site.info("test:alias")["s"], "tongs")
        self.assertEqual(site.by_id["test:oak"]["pictured"], "Oak")
        self.assertNotIn("test:inactive", site.by_id)
        self.assertNotIn("test:absent", site.by_id)
        self.assertEqual(site.by_id["test:birch"]["k"], "block")
        self.assertEqual(self.book.targets[7], "inventory-other-ash.html#recipe-other-make-ash")
        data = RecipeIndex(site).export(self.book.targets)
        self.assertEqual(data["recipes"][7][3], self.book.targets[7])
        self.assertIn(("other:ash", "inventory-other-ash"), [(r[0], r[3]) for r in data["items"]])

    def test_mob_block_fluid_and_tool_material_have_distinct_links(self):
        key = "test:slime"
        data = sample([recipe({"fl": key}), recipe({"o": [key]}), recipe({"o": ["test:crystal"]})]).w
        data["pages"].append(dict(s="slime", id=key, t="Slime", k="mob", sp="animal.png"))
        data.update(fluids={key: "Slime Fluid"}, fluid_icons={key: "liquid.png"},
                    items={key: dict(t="Slime Block", sp="cube.png"),
                           "test:crystal": dict(t="Crystal Tool Material", sp="shard.png", material=True)},
                    reference_tags={"test:monsters": ("mob", [key])})
        collect(data, set(), {key}, {}, lambda rid: rid == key)
        site = Site(data, lambda icon: icon)
        self.assertEqual(site.info(key)["s"], "inventory-test-slime")
        self.assertEqual(site.info("~" + key)["s"], "inventory-test-slime-fluid")
        self.assertEqual(site.info("test:crystal")["k"], "material")
        self.assertEqual(site.by_slug["inventory-test-slime-fluid"]["ru"], [0])
        self.assertEqual(site.by_slug["inventory-test-slime"]["ru"], [1])
        self.assertIn('href="inventory-test-slime-fluid.html"', site.ingredients.item({"fl": key}, grid=True))
        site.ingredients.reference("test:monsters")
        bundle = json.loads(site.ingredients.bundles["test:monsters"][1])
        self.assertEqual(bundle[0][0][:4], [key, "Slime", "animal.png", "slime"])
        idx = site.ingredients.index
        self.assertEqual(idx.items[idx.item("~" + key)][2:4], ("liquid.png", "inventory-test-slime-fluid"))
        self.assertEqual(idx.items[idx.item(key)][2:4], ("cube.png", "inventory-test-slime"))

    def test_material_examples_use_registered_parts_and_keep_available_fluids(self):
        from inventory_art import material_samples
        from inventory_pages import inactive_fluids
        rows = [dict(type="tconstruct:material", material="test:steel", value=1, needed=9,
                     ingredient={"item": "test:nugget"}),
                dict(type="tconstruct:material", material="test:steel", value=1, needed=1,
                     ingredient={"tag": "c:ingots/steel"})]
        samples = material_samples(rows, lambda tag: ["other:steel", "test:ingot"], lambda i: i.startswith("test:"))
        self.assertEqual(samples, {"test:steel": "test:ingot"})
        self.assertEqual(inactive_fluids({"garnished:apple_cider": {"change": "merge"},
                                          "test:removed": {"change": "cut"}}), {"test:removed"})

    def test_each_result_has_its_own_grid_and_hint_target(self):
        recipe_row = recipe({"o": ["test:oak"]})
        recipe_row["out"].append({"o": ["test:ash"]})
        site = sample([recipe_row])
        site.by_id["test:ash"]["rc"] = [0]
        book = RecipePages(site, lambda *_: None, self.out)
        rendered = book.products(0)
        self.assertEqual(re.findall(r'href="(.*?)"', rendered), [
            "tongs.html#recipe-test-tongs", "ash.html#recipe-test-tongs"])
        self.assertEqual(rendered.count('class="il part"'), 2)
        self.assertIn("</a> <a ", rendered)
        self.assertNotIn("<a ", site.references('<span class="category-name">Type · Ash</span>'))

    def test_short_table_and_shared_full_results(self):
        body = article(self.site, self.site.by_id["other:ash"], lambda _: None, self.book)
        self.assertIn('id="recipe-other-make-ash"', body)
        self.assertIn('data-tag="test:planks"', body)
        self.assertIn("<strong>Any Wood Plank</strong>", body)
        self.assertEqual(body.count('<tr class="usage">'), 4)
        self.assertIn('Show More (3)', body)
        from layout import rail, shell
        html = shell("Ash", body, rail(self.site), "inventory-other-ash.html", "test")
        self.assertIn('src="catalogue.js?v=test"', html)
        self.assertEqual(html.count('src="catalogue.js'), 1)
        key = re.search('data-uses="([a-f0-9]+)"', body)[1]
        other = self.book.render(self.site.by_id["test:birch"])
        self.assertIn('data-uses="' + key + '"', other)
        self.assertEqual(len(list((self.out / "uses").iterdir())), 1)
        raw = (self.out / "uses" / (key + ".js")).read_text()
        rows = json.loads(raw.split('",', 1)[1].removesuffix(");\n"))
        self.assertEqual(len(rows), 7)
        for i, row in enumerate(rows):
            self.assertIn(self.book.targets[i], row)
            self.assertIn("Any Wood Plank", row)
            self.assertIn("recipe-chain.html?recipe=test:tongs_", row)

    def test_lookup_rows_keep_exact_addresses_in_both_ingredient_views(self):
        from paging import PAGE_SIZE
        from recipe_parts import IngredientControls
        slot = {"o": ["test:oak", "test:birch"], "tag": "test:planks"}
        data = sample([recipe(slot)]).w
        data["hidden_items"] = ["test:oak"]
        data["equivalents"] = {"test:oak": (PAGE_SIZE, "test:former_oak")}
        data["pages"].append(dict(t="Wood", k="item", s="wood", var=[["test:birch", "Birch", 0]]))
        data["items"] = {"test:birch": {"s": "wood", "t": "Birch"}}
        site = Site(data, lambda sp: None)
        expected = {"test:oak": "removed-content--p2.html#equivalent-test:former_oak",
                    "test:birch": "wood.html#variant-test:birch"}
        index = RecipeIndex(site).export({})
        self.assertEqual({index["items"][i][0]: u for i, u in index["rows"].items()}, expected)
        controls = IngredientControls(site)
        controls.controls(slot)
        local = json.loads(controls.bundles[0][1])[0]
        self.assertEqual({i[0]: i[5] for i in local if len(i) > 5}, expected)
        for rid, url in expected.items():
            self.assertIn(url, site.item_link(rid))
            self.assertIn(url, controls.item({"o": [rid]}))

    def test_collection_rows_share_permalinks_without_empty_articles(self):
        from paging import PAGE_SIZE
        from catalogues import Catalogues
        data = sample().w
        members = [f"test:piece_{i}" for i in range(PAGE_SIZE + 3)]
        group = dict(t="Pieces", k="set", s="pieces", mem=members)
        data["pages"].append(group)
        data["items"] = {rid: dict(t=f"Copper Piece {i}", sp="piece.png") for i, rid in enumerate(members)}
        data["pages"][1]["dr"] = [{"id": members[1], "n": "1", "p": 1, "r": 1}]
        collect(data, set(), set(), {}, lambda _: True)
        site = Site(data, lambda icon: icon)
        self.assertEqual([p["id"] for p in site.inventory], [members[1]])
        self.assertEqual(site.inventory[0]["sources"], [("tongs", "Drops From")])
        self.assertEqual(site.member_links[members[0]], "pieces.html#member-test:piece_0")
        url = f"pieces--members--p2.html#member-test:piece_{PAGE_SIZE}"
        self.assertEqual(site.member_links[members[PAGE_SIZE]], url)
        self.assertIn(f'href="{url}"', site.item_link(members[PAGE_SIZE]))
        self.assertIn(f'href="{url}"', site.references(f"Use Copper Piece {PAGE_SIZE}."))
        written = {}
        cat = Catalogues(site, lambda name, title, body: written.update({name: body}), self.out)
        cat.members(group, [f"<tr><td>{site.item_link(rid)}</td><td>{rid}</td></tr>" for rid in members])
        self.assertIn(url, written["pieces--members--p2.html"])

    def test_fluid_tag_keeps_its_own_members(self):
        slot = {"fl": "test:juice", "fo": ["test:juice"], "ft": "c:apple_juice", "n": 50}
        data = sample([{**recipe(slot), 'in': [slot]}]).w
        data.update(fluids={"test:juice": "Apple Juice"}, fluid_icons={"test:juice": "juice.png"}, mods={})
        collect(data, set(), set(), {}, lambda _: False)
        site = Site(data, lambda icon: icon)
        page = site.by_id["test:juice"]
        self.assertEqual((page["k"], page["groups"]), ("fluid", ["c:apple_juice"]))
        book = RecipePages(site, lambda *_: None, self.out)
        body = article(site, page, lambda _: None, book)
        self.assertIn('<strong>Any Apple Juice</strong>', body)
        self.assertIn('data-amount="50 mB"', body)
        self.assertEqual(RecipeIndex(site).export(book.targets)["items"][0][3], page["s"])


    def test_hidden_references_keep_registry_and_exact_page(self):
        from inventory_pages import RECORD_SIZE, write_records
        slot = {"o": ["other:ash", "test:birch"], "tag": "test:planks"}
        data = sample([recipe(slot)]).w
        hidden = {f"test:wood{i}" for i in range(RECORD_SIZE)}
        hidden.add("other:ash")
        data.update(items={rid: {"t": "Ash", "sp": "wood.png"} for rid in hidden},
                    hidden_items=sorted(hidden), tags={"test:planks": slot["o"]},
                    fluids={"other:ash": "Ash"}, fluid_icons={"other:ash": "fluid.png"})
        site = Site(data, lambda sp: sp)
        pages = {}
        write_records(site, lambda name, _, body: pages.update({name: body}), "Wiki")
        self.assertEqual(len(pages), 2)
        self.assertEqual(len(site.recipe_records), len(hidden) + 1)
        for rid in (*hidden, "~other:ash"):
            url = site.recipe_records[rid]
            dest, anchor = url.split("#")
            self.assertIn(f'id="{anchor}"', pages[dest])
            self.assertIn(url, site.item_link(rid))
            self.assertNotIn(rid, site.by_id)
        self.assertIn("Hidden from the recipe viewer", pages["recipe-references.html"])
        self.assertIn("data-tag=", pages["recipe-references.html"])
        index = RecipeIndex(site)
        for rid in ("other:ash", "~other:ash"):
            self.assertEqual(index.rows[index.item(rid)], site.recipe_records[rid])


    def test_collection_uses_a_real_member_and_keeps_its_bookmark(self):
        from build import pretty
        from inventory_pages import illustrate_collections
        page = dict(k="set", s="allredstone-torchall", t="Allredstone Torchall",
                    pat="chipped:*redstone_torch*", mem=["chipped:old", "chipped:lit_redstone_torch"],
                    d="<p><b>Allredstone Torchall</b> is a set.</p>")
        named = dict(k="set", s="lamps", t="Lamps", pat="test:lamp_*")
        data = dict(pages=[page, named], hidden_items=["chipped:old"],
                    items={"chipped:old": dict(t="Old Torch", sp={"i": "old"}),
                           "chipped:lit_redstone_torch": dict(t="Lit Torch", sp={"i": "lit"})})
        illustrate_collections(data, pretty)
        self.assertEqual(page["s"], "allredstone-torchall")
        self.assertEqual(page["t"], "Redstone Torch Variants")
        self.assertIn("<b>Redstone Torch Variants</b>", page["d"])
        self.assertEqual(page["sp"]["i"], "lit")
        self.assertEqual(page["pictured"], "Lit Torch")
        self.assertEqual(page["pictured_item"], "chipped:lit_redstone_torch")
        self.assertEqual(named["t"], "Lamps")
        self.assertNotIn("sp", named)
