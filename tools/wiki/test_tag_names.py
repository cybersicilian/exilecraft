"""The readable tag is the same in an article, a grid, a chooser and a graph."""
import json
import re
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory

from recipe_chain import RecipeIndex
from tag_names import tag_label
from test_recipe_controls import recipe, sample


class TagNames(unittest.TestCase):
    def test_supply_tags_name_the_ingredient_and_its_job(self):
        self.assertEqual("Any Flower for Blue Petals", tag_label("exile_core:petal_sources/blue"))
        self.assertEqual("Any Flower for Light Blue Petals", tag_label("exile_core:petal_sources/light_blue"))
        self.assertEqual("Any Field Grass", tag_label("exile_core:field_grasses"))

    def test_old_catalogue_bookmarks_do_not_replace_active_pages(self):
        from recipe_chain import bookmarks
        with TemporaryDirectory() as tmp:
            folder = Path(tmp)
            (folder / "cat-create-deco.html").touch()
            (folder / "aeronautics.html").touch()
            active = folder / "process-mekanism-crushing.html"
            active.write_text("active", encoding="utf-8")
            bookmarks(folder, {})
            self.assertEqual(active.read_text(), "active")
            self.assertIn('href="aeronautics.html"', (folder / "create-aeronautics.html").read_text())
            self.assertIn("cat-create-deco.html", (folder / "cat-createdeco.html").read_text())
            self.assertFalse((folder / "cat-railways.html").exists())

    def test_old_process_pages_keep_their_destinations(self):
        from recipe_chain import moved_pages
        destinations = dict(moved_pages())
        for n in range(16, 26):
            self.assertEqual(destinations[f"copper--uses--p{n}"], "copper")
        self.assertEqual(destinations["lead--p6"], "lead")
        self.assertEqual(destinations["torch--uses--p4"], "torch")
        self.assertEqual(destinations["process-twilightforest-drying--p2"], "drying-rack--p2")
        self.assertEqual(destinations["process-neo-tinkers-ore-melting--p2"], "process-neo-tinkers-ore-melting")
        self.assertEqual(tag_label("exile_core:ageable_cheese"), "Any Cheese for Aging")

    def test_materials_tools_and_fluids(self):
        cases = {
            "#minecraft:planks": "Any Wood Plank",
            "minecraft:logs": "Any Wood Log",
            "minecraft:leaves": "Any Leaf Block",
            "c:cobblestones/normal": "Any Plain Cobblestone",
            "tide:cookable/cooked_fish": "Any Fish for Cooking",
            "tide:cookable/small_cooked_fish": "Any Small Fish for Cooking",
            "tide:cookable/large_cooked_fish": "Any Large Fish for Cooking",
            "tide:cookable/grilled_tuna": "Any Tuna for Grilling",
            "c:foods/cooked_fish": "Any Cooked Fish",
            "exile_core:metal_stock/rods": "Any Metal Rod",
            "c:plates/gold": "Any Gold Plate",
            "c:screws": "Any Screw",
            "c:screws/brass": "Any Brass Screw",
            "c:screws/steel": "Any Steel Screw",
            "exile_core:finishes/light_gray": "Any Light Gray Pigment",
            "exile_core:rune/bases": "Any Rune Base",
            "exile_core:rune/lenses": "Any Rune Lens",
            "exile_legends:memorial/stone": "Any Memorial Brick Block",
            "exile_legends:memorial/tablet": "Any Memorial Slab",
            "c:dusts/redstone": "Any Cinnabar Dust",
            "minecraft:redstone_ores": "Any Cinnabar Ore",
            "c:ingots/iron": "Any Iron Ingot",
            "c:nuggets/iron": "Any Iron Nugget",
            "c:gems/certus_quartz": "Any Certus Quartz Crystal",
            "exile_core:tools/saws": "Any Saw",
            "create:saws": "Any Mechanical Saw",
            "c:tools/wire_cutters": "Any Pair of Wire Cutters",
            "~minecraft:water": "Any Water",
            "c:raw_materials/dyes/black": "Any Black Dye Ingredient",
            "garnished:stone_types/zultanite/light_gray": "Any Light Gray Zultanite Block",
            "iceandfire:storage_blocks/scales/dragon/ice": "Any Ice Dragon Scale Block",
            "exile_core:ethanol": "Any Ethanol Bucket",
            "~c:ethanol": "Any Ethanol",
            "future:bookshelves": "Any Bookshelf",
        }
        for tag, label in cases.items():
            with self.subTest(tag=tag):
                self.assertEqual(tag_label(tag), label)

    def test_category_names_and_local_recipe_uses(self):
        self.assertEqual(tag_label("c:is_tree/coniferous", "biome"), "Any Biome with Conifers")
        self.assertEqual(tag_label("minecraft:coals"), "Any Coal or Coal Substitute")
        self.assertEqual(tag_label("c:crops/maple"), "Any Maple Syrup")
        self.assertEqual(tag_label("c:rods"), "Any Rod")

    def test_category_members_keep_independent_recipe_chains(self):
        from recipe_inputs import dependencies_of
        from layout import view_category
        product = {"out": [{"o": ["test:ash"]}], "in": [{"o": ["test:logs"]}]}
        raw = {"out": [{"o": ["test:logs"]}], "in": []}
        other = {"out": [{"o": ["test:nail"]}], "in": []}
        rows = [product, raw, other]
        self.assertFalse(dependencies_of([], rows))
        self.assertEqual(dependencies_of([], rows, roots=iter(["test:ash"])), [product, raw])
        site = sample()
        site.w["catalogue_tags"] = {"Food": "test:planks"}
        page = view_category(site, "Food")
        self.assertIn('data-tag="test:planks"', page)
        self.assertIn("Any Wood Plank", page)
        graph = RecipeIndex(site).export({})
        self.assertEqual(graph["recipes"], [])
        self.assertEqual(graph["tagLabels"]["test:planks"], "Any Wood Plank")
        self.assertEqual(len(graph["tags"][0][1]), 3)

    def test_grid_and_member_payload_keep_the_exact_id(self):
        name = "minecraft:planks"
        r = recipe({"tag": name, "o": ["test:ash"]})
        site = sample([r])
        site.w["tags"][name] = site.w["tags"]["test:planks"]
        page = site.recipe_table([0], "Crafting")
        self.assertEqual(page.count('data-tag="minecraft:planks"'), 3)
        self.assertEqual(page.count('Any Wood Plank · #minecraft:planks'), 3)
        self.assertIn("<strong>Any Wood Plank</strong>", page)
        self.assertNotIn(">#minecraft:planks<", page)
        digest, = set(re.findall(r'data-choices="([0-9a-f]+)"', page))
        with TemporaryDirectory() as tmp:
            site.ingredients.write(Path(tmp))
            raw = (Path(tmp) / "ingredients" / (digest + ".js")).read_text()
        items, allowed, tags, _ = json.loads(raw.split('",', 1)[1].removesuffix(');\n'))
        self.assertEqual(len(items), 3)
        self.assertEqual(len(allowed), 1)
        self.assertEqual((tags[0][0], tags[0][2]), (name, "Any Wood Plank"))
        data = RecipeIndex(site).export({})
        self.assertEqual(data["tagLabels"], {name: "Any Wood Plank"})
        self.assertEqual(len(data["tags"][0][1]), 3)

    def test_hidden_tag_members_are_explicit_and_selectable(self):
        from recipe_parts import IngredientControls
        slot = {"tag": "test:planks", "o": ["test:oak", "test:ash"]}
        site = sample([recipe(slot)])
        site.w["hidden_items"] = ["test:oak"]
        controls = IngredientControls(site)
        self.assertEqual(controls.examples(slot), ["test:ash"])
        self.assertEqual(controls.examples({"o": ["test:oak"]}), ["test:oak"])
        slot_id = controls.index.input(slot)[0]
        controls.bundle(slot_id)
        items, allowed, tags, _ = json.loads(controls.bundles[slot_id][1])
        self.assertEqual([items[i][0] for i in allowed], slot["o"])
        self.assertEqual([r[0] for r in items if r[4:]], ["test:oak"])
        self.assertEqual(len(tags[0][1]), 3)
        graph = RecipeIndex(site).export({})
        self.assertEqual([graph["items"][i][0] for i in graph["hidden"]], ["test:oak"])

    def test_player_terms_never_rename_real_registry_ids(self):
        from sitegen import player_page
        key = "c:dusts/redstone"
        raw = f'<button data-tag="{key}" aria-label="2 × Redstone Dust · #{key}">Redstone Dust</button>'
        self.assertEqual(player_page(raw), raw.replace("Redstone Dust", "Cinnabar Dust"))
        self.assertEqual(player_page("<div>minecraft:redstone</div>"), "<div>minecraft:redstone</div>")

    def test_habitats_and_non_item_registries(self):
        for name, kind, result in [
            ("exile_wilderness:spawns/tree_frog", "biome", "Any Tree Frog Habitat"),
            ("c:is_badlands", "biome", "Any Badlands Biome"),
            ("exile_wilderness:dye_plant/four_oclock", "biome", "Any Four O’Clock Habitat"),
            ("minecraft:load", "function", "Any Function Run on Load"),
            ("exile_tinkers:tier_8_heads", "material", "Any Tier 8 Tool Head Material"),
            ("exile_core:pelted", "mob", "Any Fur-Bearing Animal"),
            ("minecraft:village", "structure", "Any Village"),
        ]:
            self.assertEqual(tag_label(name, kind), result)
        import build
        from unittest.mock import patch
        with patch.object(build.W, "tags", {"worldgen/structure:minecraft:village": ["minecraft:village_desert"],
                                           "entity_type:test:bears": ["test:bear"]}):
            self.assertEqual(build.tag_registry("minecraft:village", True), ("worldgen/structure", "minecraft:village"))
            self.assertEqual(build.tag_registry("test:bears"), ("entity_type", "test:bears"))
            self.assertEqual(build.tag_members("test:bears", "entity_type"), ["test:bear"])

    def test_prose_and_registry_names(self):
        site = sample()
        site.w["reference_tags"] = {"c:is_forest": ("biome", ["test:woods"])}
        page = site.fix_links("Try #test:planks, #c:is_forest or #test:planks.")
        self.assertEqual(page.count("<strong>Any Wood Plank</strong>"), 2)
        self.assertIn("<strong>Any Forest Biome</strong>", page)
        self.assertIn('data-tag="c:is_forest"', page)
        self.assertIn('aria-haspopup="dialog"', page)

    def test_mod_and_field_copy_bind_fluids_and_bare_tags_without_inventing_a_quantity(self):
        site = sample()
        site.w["text_fluids"] = {"c:experience": ["sample:experience"]}
        site.w["bare_tags"] = ["c:experience", "test:planks"]
        page = site.references("<p>Use c:experience, test:planks or #test:planks.</p>")
        self.assertEqual(page.count('data-tag="test:planks"'), 2)
        self.assertEqual(page.count('data-tag="c:experience"'), 1)
        self.assertIn("Any Liquid Resonance", page)
        self.assertNotIn("1 mB", page)
        self.assertNotIn("<button", site.references('<a href="x.html">c:experience</a>'))
        self.assertEqual(site.references("other:planks"), "other:planks")
        self.assertEqual(site.ingredients.index.items[0][0], "~sample:experience")
