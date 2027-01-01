"""Compare published item facts and same-name links with their sources."""
import unittest
from unittest.mock import patch

import build
import makeup
from player_tables import CORE, read, resources
from views import initial, order_key


class ItemElements(unittest.TestCase):
    def test_base_first_then_larger_parts_then_file_order(self):
        base = {"ore": "Fe O", "untouched": "C H"}
        parts = {"salt": "Na Cl", "water": "H O", "carbon": "C O"}
        rows = {"ore": {"salt": 1, "water": 3, "carbon": 3}, "drink": {"water": 2}}
        self.assertEqual(makeup.merge_compounds(base, parts, rows), {
            "ore": ["Fe", "O", "H", "C", "Na", "Cl"], "untouched": ["C", "H"], "drink": ["H", "O"],
        })

    def test_missing_or_nonpositive_parts_cannot_add_elements(self):
        rows = {"fruit": {"absent": 3, "water": 0}, "other": {"water": -1}}
        self.assertEqual(makeup.merge_compounds({"fruit": "C"}, {"water": "H O"}, rows), {"fruit": ["C"]})

    def test_player_table_matches_all_builtin_rows(self):
        table = read(resources("exile_core") / "assets/exile_core/makeup.json")
        parts = read(CORE / "makeup/compounds.json")
        with patch.object(build, "item_makeups", side_effect=AssertionError("Unexpected recipe inference")):
            source = build.chemistry([{"id": "other:new_food", "k": "food"}], authoring=False)
        self.assertEqual(source.formulas, table["formulas"])
        self.assertEqual(source.minerals, table["minerals"])
        expected = {item: symbols.split() for item, symbols in table["items"].items()}
        for item, row in parts["items"].items():
            elements = expected.setdefault(item, [])
            for part in sorted(row, key=row.get, reverse=True):
                for symbol in parts["compounds"][part]["elements"].split():
                    if symbol not in elements:
                        elements.append(symbol)
        self.assertEqual(source.by_item, expected)
        self.assertNotIn("other:new_food", source.by_item)

    def test_animal_lead_and_metal_keep_separate_chemistry(self):
        rules = read(build.HERE / "makeup.json")
        rules["rules"].append({"re": r"lead\b", "el": "Pb"})
        ids = ["minecraft:lead", "tfmg:lead_ingot", "tfmg:lead_ore", "tfmg:lead_sheet", "minecraft:iron_ingot"]
        solved = makeup.Solver(rules).solve(ids, [], lambda _: (), {"minecraft:lead": "Lead"})
        self.assertEqual(solved["minecraft:lead"], ["C", "H", "O", "N", "S"])
        for item in ids[1:4]:
            self.assertIn("Pb", solved[item])
        self.assertEqual(solved["minecraft:iron_ingot"], ["Fe"])
        source = build.chemistry([], authoring=False)
        self.assertEqual(source.by_item["minecraft:lead"], solved["minecraft:lead"])
        for item in ids[1:4]:
            self.assertIn("Pb", source.by_item[item])
        self.assertEqual(source.by_item["minecraft:iron_ingot"], ["Fe"])

    def test_public_export_includes_displayed_items_without_publishing_hidden_rows(self):
        item = "other:book"
        source = build.Chemistry({item: ["C", "H"], "other:hidden": ["Fe"]}, {}, {item: "CH"})
        with patch.object(build, "W", build.Wiki()), patch.object(build, "MODS", {}):
            public = build.makeup_file(source, [], displayed={item})
            authored = build.makeup_file(source, [], displayed=set())
        self.assertEqual(public["items"], {item: "C H"})
        self.assertEqual(public["formulas"], {item: "CH"})
        self.assertFalse(authored["items"])
        self.assertIn("--makeup-out", authored["_about"])
        self.assertNotIn("--makeup-out", public["_about"])

    def test_authoring_uses_the_solver_and_formula_override(self):
        rules = {"formulas": {"test:salt": "NaCl"}, "minerals": {"test:ore": "Calcite"}}
        guesses = {"test:salt": ["O"], "test:board": ["C", "H", "O"]}
        with patch("player_tables.read", return_value=rules), patch.object(build, "item_makeups", return_value=guesses):
            source = build.chemistry([], authoring=True)
        self.assertEqual(source.by_item["test:salt"], ["Na", "Cl"])
        self.assertEqual(source.by_item["test:board"], ["C", "H", "O"])
        self.assertEqual(source.minerals, rules["minerals"])


class SharedTitles(unittest.TestCase):
    def test_world_links_and_neighbours_ignore_discovery_order(self):
        places = [("minecraft", "dark-forest"), ("twilightforest", "dark-forest-biome")]
        for order in (places, places[::-1]):
            with self.subTest(order=order), patch.object(build, "W", build.Wiki()), patch.object(build, "TITLE_MAP", {}):
                for mod, slug in order:
                    build.W.page(slug, t="Dark Forest", k="biome", slug=slug, m=mod)
                build.W.page("spider", t="King Spider", k="mob", slug="king-spider", m="twilightforest")
                build.W.page("enderman", t="Dark Oak Enderman", k="mob", slug="dark-oak-enderman", m="endermanoverhaul")
                titles = build.build_title_re()
                for page, dest in (("spider", "dark-forest-biome"), ("enderman", "dark-forest")):
                    text = build.autolink("In the dark forest.", titles, page, set(), player=True)
                    self.assertEqual(text, f"In the <a href='#{dest}'>dark forest</a>.")
                plain = build.autolink("Dark Forest", titles, "dark-forest-biome", set(), player=True)
                self.assertEqual(plain, "Dark Forest")
                nav = build.build_navs()["biomes"]["g"][0][1]
                self.assertEqual([slug for slug, _ in nav], [slug for _, slug in places])

    def test_skill_and_dimension_names_keep_their_established_subjects(self):
        with patch.object(build, "W", build.Wiki()), patch.object(build, "TITLE_MAP", {}):
            build.W.page("skill", t="Naturalist", k="skill", m="exile_core", slug="skill-naturalist")
            build.W.page("mod", t="Naturalist", k="mod", m="naturalist", slug="naturalist")
            build.W.page("dimension", t="The End", k="biome", sub="Dimension", m="dimension", slug="the-end")
            build.W.page("biome", t="The End", k="biome", m="minecraft", slug="the-end-vanilla")
            build.W.page("mob", t="Red Fox", k="mob", m="naturalist", slug="red-fox")
            titles = build.build_title_re()
            text = build.autolink("Naturalist in The End.", titles, "mob", set(), player=True)
            self.assertEqual(text, "<a href='#skill-naturalist'>Naturalist</a> in <a href='#the-end'>The End</a>.")

    def test_directory_sort_uses_slug_to_keep_letter_and_page_stable(self):
        rows = [{"t": "The Ruins", "s": "ruins-b"}, {"t": "Ruins", "s": "ruins-a"}]
        self.assertEqual([initial(row) for row in rows], ["R", "R"])
        self.assertEqual(sorted(rows, key=order_key), rows[::-1])
